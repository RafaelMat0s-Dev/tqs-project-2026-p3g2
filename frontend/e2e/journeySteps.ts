import { expect, type Page } from "@playwright/test";
import { staffNav } from "./staffNav";

export async function signInAsGuest(page: Page, code: string) {
  await page.goto("/login");
  await page.getByLabel("Código pessoal").fill(code);
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
}

export async function signInAsStaff(page: Page, email: string, password: string) {
  await page.goto("/entrar");
  await page.getByLabel("Email profissional").fill(email);
  await page.getByLabel("Palavra-passe").fill(password);
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).toHaveURL(/\/painel$/);
}

export async function importStay(page: Page, checkIn: string, checkOut: string, includeMinor = false) {
  const occupants = [{ ref: "e2e-guest", name: "Leonor E2E", birthDate: "1990-01-01" }];
  if (includeMinor) {
    occupants.push({
      ref: "e2e-minor",
      name: "Duarte E2E",
      birthDate: `${new Date().getUTCFullYear() - 17}-01-01`,
    });
  }
  await (await staffNav(page)).getByRole("link", { name: "Importar estadias" }).click();
  await page.getByLabel("Ficheiro de estadias (JSON)").setInputFiles({
    name: "estadia-e2e.json",
    mimeType: "application/json",
    buffer: Buffer.from(
      JSON.stringify({
        stays: [
          {
            externalRef: "e2e-stay",
            checkIn,
            checkOut,
            occupants,
          },
        ],
      }),
    ),
  });
  await page.getByRole("button", { name: "Importar", exact: true }).click();
}

export async function importedCode(page: Page, name: string) {
  const row = page.getByRole("row").filter({ has: page.getByRole("cell", { name, exact: true }) });
  await expect(row).toBeVisible();
  const cell = row.getByRole("cell").nth(2);
  await expect(cell).toHaveText(/\S+/);
  return (await cell.innerText()).trim();
}

export async function openStayAndReadCode(page: Page, checkIn: string, checkOut: string) {
  await importStay(page, checkIn, checkOut);
  return importedCode(page, "Leonor E2E");
}

export async function closeTripAsOperator(page: Page, vehicleCode: string) {
  await (await staffNav(page)).getByRole("link", { name: "Viagens em curso" }).click();
  const trip = page
    .getByRole("listitem")
    .filter({ has: page.getByRole("heading", { name: vehicleCode, exact: true }) });
  await trip.getByRole("button", { name: "Fecho forçado", exact: true }).click();
  await trip.getByRole("button", { name: "Confirmar fecho forçado" }).click();
  await expect(page.getByRole("status")).toContainText(`Viagem da ${vehicleCode} encerrada. Encargo:`);
  await expect(trip).toHaveCount(0);
}

export async function expectTripInHistory(page: Page, tripPath: string, vehicleCode: string, charge: string) {
  await page.goto("/historico");
  const item = page
    .getByRole("list", { name: "O meu histórico de viagens" })
    .getByRole("listitem")
    .filter({
      has: page.locator(`a[href="${tripPath}"]`),
    });
  await expect(item).toContainText(vehicleCode);
  await expect(item).toContainText("Terminada");
  await expect(item.locator(".history-charge-total dd")).toHaveText(charge);
}
