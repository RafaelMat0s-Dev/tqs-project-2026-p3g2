import { staffNav } from "./staffNav";
import AxeBuilder from "@axe-core/playwright";
import { expect, type Page } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

const RUI = {
  id: "r1",
  email: "rui@marazul.test",
  displayName: "Rui Sampaio",
  role: "COORDINATOR",
  active: true,
};
const HELENA = {
  id: "h1",
  email: "helena@marazul.test",
  displayName: "Helena Quaresma",
  role: "CLIENT_MANAGER",
  active: true,
};

type Bike = {
  id: string;
  code: string;
  type: string;
  baseHubCode: string;
  status: string;
  batteryPercentage: number | null;
  lastReadingAt: string | null;
};

function bike(code: string, status: string, type = "E_BIKE", hub = "sao-bras"): Bike {
  return { id: code, code, type, baseHubCode: hub, status, batteryPercentage: null, lastReadingAt: null };
}

async function fakeBackend(page: Page, account: typeof RUI) {
  const fleet: Bike[] = [bike("B-17", "MAINTENANCE"), bike("B-40", "RETIRED")];
  const answer = (route: Parameters<Parameters<Page["route"]>[1]>[0], saved: Bike) => {
    const index = fleet.findIndex((vehicle) => vehicle.id === saved.id);
    if (index >= 0) fleet[index] = saved;
    else fleet.push(saved);
    return route.fulfill({ json: saved });
  };

  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => route.fulfill({ json: account }));
  await page.route("**/api/contract", (route) => route.fulfill({ status: 403, json: { status: 403 } }));
  await page.route("**/api/locations", (route) => route.fulfill({ status: 403, json: { status: 403 } }));
  await page.route("**/api/vehicles/low-battery-threshold", (route) =>
    route.fulfill({ json: { minimumBatteryPercentage: 25 } }),
  );
  await page.route("**/api/vehicles", (route) => {
    if (!["COORDINATOR", "TECHNICIAN"].includes(account.role))
      return route.fulfill({ status: 403, json: { status: 403 } });
    if (route.request().method() === "POST") {
      const body = route.request().postDataJSON() as { code: string; type: string; baseHubCode: string };
      return answer(route, bike(body.code, "DISABLED", body.type, body.baseHubCode));
    }
    return route.fulfill({ json: fleet });
  });
  await page.route(/\/api\/vehicles\/[^/]+\/(activate|deactivate|retire)$/, (route) => {
    const [, id, action] = new URL(route.request().url()).pathname.match(/vehicles\/([^/]+)\/(\w+)$/)!;
    const current = fleet.find((vehicle) => vehicle.id === id)!;
    if (action === "activate" && current.status === "RETIRED") {
      return route.fulfill({
        status: 422,
        json: { status: 422, rule: "VEHICLE_LIFECYCLE", detail: "Transição inválida: Abatida → Disponível" },
      });
    }
    const status = { activate: "AVAILABLE", deactivate: "DISABLED", retire: "RETIRED" }[action]!;
    return answer(route, { ...current, status });
  });
}

async function expectAccessible(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  expect(results.violations).toEqual([]);
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(overflow).toBe(false);
}

test.describe("@SCRUM-337 gestão da frota", () => {
  test("o Rui regista a B-61, ativa-a, vê o erro da abatida e abate a B-61", async ({ page }) => {
    await fakeBackend(page, RUI);
    await page.goto("/painel");
    await (await staffNav(page)).getByRole("link", { name: "Gestão da frota" }).click();

    await expect(page.getByRole("heading", { level: 1, name: "Gestão da frota" })).toBeVisible();
    await expectAccessible(page);

    await page.getByLabel("Código", { exact: true }).fill("B-61");
    await page.getByLabel("Tipo", { exact: true }).selectOption({ label: "Elétrica" });
    await page.getByLabel("Hub", { exact: true }).selectOption({ label: "São Brás" });
    await expectAccessible(page);
    await page.getByRole("button", { name: "Registar bicicleta" }).click();

    await expect(page.getByRole("status").filter({ hasText: "B-61 registada. Está Inativa" })).toBeVisible();
    await expect(page.getByRole("row", { name: /B-61/ })).toContainText("Inativa");

    await page.getByRole("button", { name: "Ativar B-61", exact: true }).click();
    await expect(page.getByRole("row", { name: /B-61/ })).toContainText("Disponível");

    await page.getByRole("button", { name: "Ativar B-40", exact: true }).click();
    await expect(page.getByRole("status")).toHaveText("Transição inválida: Abatida → Disponível");
    await expectAccessible(page);

    await page.getByRole("button", { name: "Abater B-61" }).click();
    await expectAccessible(page);
    await page.getByRole("button", { name: "Confirmar abate" }).click();
    await expect(page.getByText("B-61 abatida.")).toBeVisible();
    await expect(page.getByRole("row", { name: /B-61/ })).toContainText("Abatida");
  });

  test("a Helena não tem acesso à gestão da frota", async ({ page }) => {
    await fakeBackend(page, HELENA);
    await page.goto("/painel/frota/gestao");

    await expect(page.getByRole("heading", { level: 1, name: "Sem acesso" })).toBeVisible();
    await expectAccessible(page);
  });
});
