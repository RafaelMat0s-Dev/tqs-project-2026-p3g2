import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { expect, type APIRequestContext, type Page } from "@playwright/test";
import { signInAsGuest } from "../journeySteps";

export function adminCredentials() {
  const email = process.env.MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL;
  const password = process.env.MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD;
  if (!email || !password) throw new Error("Faltam as credenciais do administrador do ambiente Playwright.");
  return { email, password };
}

async function csrf(request: APIRequestContext) {
  const response = await request.get("/api/auth/csrf");
  await expect(response).toBeOK();
  const { headerName, token } = (await response.json()) as { headerName: string; token: string };
  return { [headerName]: token };
}

export async function createStaff(
  request: APIRequestContext,
  role: "COORDINATOR" | "CLIENT_MANAGER",
  displayName: string,
) {
  await expect(
    await request.post("/api/auth/login", { headers: await csrf(request), data: adminCredentials() }),
  ).toBeOK();
  const email = `${role.toLowerCase()}@marazul.test`;
  const password = "e2e-local-staff-password";
  await expect(
    await request.post("/api/auth/staff", {
      headers: await csrf(request),
      data: { email, password, displayName, role },
    }),
  ).toBeOK();
  return { email, password };
}

export async function searchFromHotel(page: Page) {
  await page.getByLabel("Onde está?").selectOption("hotel-alvina-mar");
  await page.getByRole("button", { name: "Ver bicicletas" }).click();
  return page.getByRole("list", { name: "Bicicletas disponíveis" });
}

export async function availableBicycle(page: Page, guestCode = "MARTA-2026") {
  await signInAsGuest(page, guestCode);
  const list = await searchFromHotel(page);
  // The simulator supplies telemetry asynchronously after the backend becomes ready.
  await expect(async () => {
    await page.reload();
    await expect(list.getByRole("listitem").first()).toBeVisible({ timeout: 1_500 });
  }).toPass({ timeout: 35_000 });
  const row = list.getByRole("listitem").first();
  const code = (await row.locator(".search-code").innerText()).trim();
  return { row, code };
}

export async function unlockBicycle(page: Page) {
  const { row, code } = await availableBicycle(page);
  await row.getByRole("button", { name: new RegExp(`^Reservar (agora )?a ${code}$`) }).click();
  return { code, tripPath: await confirmAndUnlock(page) };
}

export async function confirmAndUnlock(page: Page) {
  await page.getByRole("button", { name: "Confirmar reserva" }).click();
  await page.getByRole("link", { name: "Desbloquear agora" }).click();
  await page.getByLabel("Para onde vai?").selectOption("praia-da-ribeira");
  await page.getByRole("button", { name: "Desbloquear bicicleta", exact: true }).click();
  await expect(page).toHaveURL(/\/viagens\/[0-9a-f-]+$/);
  return new URL(page.url()).pathname;
}

export async function seedDestinationBikes(request: APIRequestContext) {
  const operator = await createStaff(request, "COORDINATOR", "Rui E2E");
  await expect(
    await request.post("/api/auth/login", { headers: await csrf(request), data: operator }),
  ).toBeOK();
  const hubId = "hotel-alvina-mar";
  // Both bikes pass the hub minimum (25%). The route to Praia da Ribeira needs 30%.
  // The simulator only publishes readings for the demo fleet B-01 through B-60.
  for (const [code, batteryPercentage] of [
    ["B-91", 80],
    ["B-92", 29],
  ] as const) {
    const registered = await request.post("/api/vehicles", {
      headers: await csrf(request),
      data: { code, type: "E_BIKE", baseHubCode: hubId },
    });
    await expect(registered).toBeOK();
    const { id } = (await registered.json()) as { id: string };
    await expect(
      await request.patch(`/api/vehicles/${id}/activate`, { headers: await csrf(request) }),
    ).toBeOK();
    const reading = {
      vehicleId: code,
      originAt: new Date().toISOString(),
      batteryPercentage,
      locked: true,
      hubId,
      shock: false,
    };
    execFileSync(
      "docker",
      [
        "compose",
        "exec",
        "-T",
        "mosquitto",
        "sh",
        "-c",
        'exec mosquitto_pub -u simulator -P "$MQTT_SIMULATOR_PASSWORD" -q 1 -t "$1" -m "$2"',
        "sh",
        `marazul/vehicles/${code}/telemetry`,
        JSON.stringify(reading),
      ],
      { cwd: fileURLToPath(new URL("../../../", import.meta.url)), timeout: 10_000 },
    );
    await expect
      .poll(async () => {
        const state = await request.get(`/api/telemetry/vehicles/${code}`);
        return state.ok() ? ((await state.json()) as { batteryPercentage: number }).batteryPercentage : null;
      })
      .toBe(batteryPercentage);
  }
}

export function priceInSummary(page: Page) {
  return page
    .getByRole("region", { name: "Encargo da viagem" })
    .getByText("Total", { exact: true })
    .locator("xpath=following-sibling::dd[1]");
}
