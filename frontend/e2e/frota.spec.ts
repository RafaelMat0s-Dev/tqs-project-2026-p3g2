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

function bike(code: string, status: string, battery: number | null, hub: string) {
  return {
    id: code,
    code,
    type: "E_BIKE",
    baseHubCode: hub,
    status,
    batteryPercentage: battery,
    lastReadingAt: battery === null ? null : "2026-11-20T14:31:07Z",
  };
}

const FLEET = [
  bike("B-03", "AVAILABLE", 80, "hotel-alvina-mar"),
  bike("B-05", "AVAILABLE", 24, "hotel-alvina-mar"),
  bike("B-06", "AVAILABLE", 25, "praia-da-ribeira"),
  bike("B-09", "RESERVED", 70, "praia-da-ribeira"),
  bike("B-11", "IN_USE", 50, "sao-bras"),
  bike("B-17", "MAINTENANCE", 60, "sao-bras"),
  bike("B-33", "DISABLED", null, "sao-bras"),
];

async function fakeBackend(
  page: Page,
  account: typeof RUI,
  vehicles: (route: Parameters<Parameters<Page["route"]>[1]>[0]) => Promise<void>,
) {
  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => route.fulfill({ json: account }));
  await page.route("**/api/vehicles", vehicles);
  await page.route("**/api/vehicles/low-battery-threshold", (route) =>
    route.fulfill({ json: { minimumBatteryPercentage: 25 } }),
  );
  await page.route("**/api/contract", (route) => route.fulfill({ status: 403, json: { status: 403 } }));
}

async function expectAccessible(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  expect(results.violations).toEqual([]);
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(overflow).toBe(false);
}

function codes(page: Page) {
  return page.getByRole("table", { name: "Bicicletas da frota" }).getByRole("rowheader");
}

test.describe("@US-E4-02 painel da frota", () => {
  test("o Rui abre a frota pelo painel e filtra por bateria baixa, estado e hub", async ({ page }) => {
    await fakeBackend(page, RUI, (route) => route.fulfill({ json: FLEET }));
    await page.goto("/painel");
    await (await staffNav(page)).getByRole("link", { name: "Frota", exact: true }).click();

    await expect(page.getByRole("heading", { level: 1, name: "Painel da frota" })).toBeVisible();
    await expect(codes(page)).toHaveText(["B-03", "B-05", "B-06", "B-09", "B-11", "B-17", "B-33"]);
    await expect(page.getByRole("row", { name: /B-05/ })).toContainText("24 %");
    await expect(page.getByRole("row", { name: /B-05/ })).toContainText("Hotel Alvina Mar");
    await expect(page.getByRole("row", { name: /B-05/ }).locator("time")).toHaveAttribute(
      "title",
      "20/11/2026, 14:31",
    );
    await expectAccessible(page);

    await page.getByRole("checkbox", { name: "Bateria baixa (abaixo de 25 %)" }).check();
    await expect(codes(page)).toHaveText(["B-05"]);
    await expect(page.getByText("1 de 7 bicicletas")).toBeVisible();

    await page.getByRole("checkbox", { name: "Bateria baixa (abaixo de 25 %)" }).uncheck();
    await page.getByLabel("Estado", { exact: true }).selectOption({ label: "Disponível" });
    await page.getByLabel("Hub", { exact: true }).selectOption({ label: "Praia da Ribeira" });
    await expect(codes(page)).toHaveText(["B-06"]);

    await page.getByLabel("Estado", { exact: true }).selectOption({ label: "Abatida" });
    await expect(page.getByText("Nenhuma bicicleta corresponde aos filtros.")).toBeVisible();
    await expectAccessible(page);

    await page.getByRole("button", { name: "Limpar filtros" }).click();
    await expect(codes(page)).toHaveCount(7);

    await page.getByRole("link", { name: "Voltar ao painel" }).click();
    await expect(page.getByRole("heading", { level: 1, name: "Olá, Rui" })).toBeVisible();
  });

  test("a Helena não tem acesso ao painel da frota", async ({ page }) => {
    await fakeBackend(page, HELENA, (route) => route.fulfill({ status: 403, json: { status: 403 } }));
    await page.goto("/painel/frota");

    await expect(page.getByRole("heading", { level: 1, name: "Sem acesso" })).toBeVisible();
    await expectAccessible(page);
  });

  test("uma falha da API mostra o erro e permite tentar de novo", async ({ page }) => {
    let failing = true;
    await fakeBackend(page, RUI, (route) =>
      failing ? route.fulfill({ status: 500, json: { status: 500 } }) : route.fulfill({ json: FLEET }),
    );
    await page.goto("/painel/frota");

    await expect(page.getByRole("alert")).toHaveText("Não foi possível carregar a frota.");
    await expectAccessible(page);
    failing = false;
    await page.getByRole("button", { name: "Tentar de novo" }).click();
    await expect(codes(page)).toHaveCount(7);
  });

  test("@US-E5-02 o Rui confirma o alerta de choque e este deixa de aparecer", async ({ page }) => {
    await fakeBackend(page, RUI, (route) => route.fulfill({ json: FLEET }));
    const alert = {
      id: "a1",
      vehicleCode: "B-17",
      hubCode: "sao-bras",
      detectedAt: new Date().toISOString(),
      acknowledgedAt: null,
      acknowledgedBy: null,
    };
    let acknowledged = false;
    await page.route("**/api/alerts", (route) => route.fulfill({ json: acknowledged ? [] : [alert] }));
    await page.route("**/api/alerts/a1/ack", (route) => {
      expect(route.request().method()).toBe("PATCH");
      acknowledged = true;
      return route.fulfill({
        json: { ...alert, acknowledgedAt: new Date().toISOString(), acknowledgedBy: "Rui" },
      });
    });
    await page.goto("/painel/frota");
    const confirm = page.getByRole("button", { name: "Confirmar alerta da B-17" });
    await expect(confirm).toBeVisible();
    await confirm.click();
    await expect(confirm).toHaveCount(0);
    expect(acknowledged).toBe(true);
    await page.reload();
    await expect(page.getByRole("heading", { name: "Painel da frota" })).toBeVisible();
    await expect(confirm).toHaveCount(0);
  });
});
