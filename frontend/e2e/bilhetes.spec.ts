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

const CONTRACT = {
  version: 1,
  effectiveFrom: "1970-01-01T00:00:00Z",
  slaCriticalHours: 4,
  slaNormalHours: 24,
  slaPlannedHours: 72,
};

function bike(code: string, status: string, hub: string) {
  return {
    id: code,
    code,
    type: "E_BIKE",
    baseHubCode: hub,
    status,
    batteryPercentage: 80,
    lastReadingAt: null,
  };
}

const FLEET = [
  bike("B-04", "AVAILABLE", "sao-bras"),
  bike("B-17", "AVAILABLE", "hotel-alvina-mar"),
  bike("B-117", "IN_USE", "praia-da-ribeira"),
  bike("B-09", "MAINTENANCE", "praia-da-ribeira"),
];

const DANGER = "rgb(180, 35, 24)";

const LATE = {
  id: "t1",
  vehicleCode: "B-09",
  severity: "NORMAL",
  description: "Corrente partida",
  openedAt: "2026-12-01T09:00:00Z",
  deadline: "2026-12-02T09:00:00Z",
  state: "OPEN",
  overdue: true,
};

const OPENED = {
  id: "t2",
  vehicleCode: "B-17",
  severity: "CRITICAL",
  description: "Travão traseiro não segura",
  openedAt: "2026-12-09T10:00:00Z",
  deadline: "2026-12-09T14:00:00Z",
  state: "OPEN",
  overdue: false,
};

async function fakeBackend(page: Page, opening: { status: number; json: object }) {
  let opened = false;
  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => route.fulfill({ json: RUI }));
  await page.route("**/api/contract", (route) => route.fulfill({ json: CONTRACT }));
  await page.route("**/api/vehicles/low-battery-threshold", (route) =>
    route.fulfill({ json: { minimumBatteryPercentage: 25 } }),
  );
  await page.route("**/api/vehicles", (route) =>
    route.fulfill({
      json: opened ? FLEET.map((v) => (v.code === "B-17" ? { ...v, status: "MAINTENANCE" } : v)) : FLEET,
    }),
  );
  await page.route("**/api/tickets/technicians", (route) =>
    route.fulfill({ json: [{ id: "u-nidia", name: "Nídia Tavares" }] }),
  );
  await page.route("**/api/tickets", (route) => {
    if (route.request().method() === "POST") {
      opened = opening.status === 201;
      return route.fulfill(opening);
    }
    return route.fulfill({ json: opened ? [LATE, OPENED] : [LATE] });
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

function picker(page: Page) {
  return page.getByRole("combobox", { name: "Bicicleta" });
}

async function expectListBelow(page: Page) {
  const field = await picker(page).boundingBox();
  const list = await page.getByRole("listbox", { name: "Bicicletas" }).boundingBox();
  expect(field).not.toBeNull();
  expect(list).not.toBeNull();
  expect(list!.y).toBeGreaterThanOrEqual(field!.y + field!.height);
}

async function fillTicket(page: Page) {
  await picker(page).fill("17");
  await expectListBelow(page);
  await page.getByRole("option", { name: /^B-17 ·/ }).click();
  await expect(picker(page)).toHaveValue("B-17 · Hotel Alvina Mar · Elétrica · Disponível");
  await page.getByRole("radio", { name: /Crítica/ }).check();
  await page.getByRole("textbox", { name: "Descrição da avaria" }).fill("Travão traseiro não segura");
  await page.getByRole("button", { name: "Abrir bilhete" }).click();
}

test.describe("@US-E10-01 abrir bilhete de manutenção", () => {
  test("o Rui abre um bilhete pelo painel e vê-o na lista por prazo", async ({ page }) => {
    await fakeBackend(page, { status: 201, json: OPENED });
    await page.goto("/painel");
    await (await staffNav(page)).getByRole("link", { name: "Bilhetes de manutenção" }).click();

    await expect(page.getByRole("heading", { level: 1, name: "Bilhetes de manutenção" })).toBeVisible();
    await expect(page.getByRole("list", { name: "Bilhetes abertos" }).getByRole("listitem")).toHaveCount(1);
    await expect(page.getByText("Fora do prazo")).toBeVisible();
    await expect(page.getByText("Praia da Ribeira · Elétrica · Em manutenção")).toBeVisible();
    await expectAccessible(page);

    await picker(page).click();
    await expectListBelow(page);
    await expectAccessible(page);
    await picker(page).press("Escape");

    await fillTicket(page);

    const done = page.getByRole("status").filter({ hasText: "Bilhete aberto para a B-17" });
    await expect(done).toHaveText(
      "Bilhete aberto para a B-17. A bicicleta saiu de serviço. Prazo: 09/12 às 14:00.",
    );
    await expect(done).toBeFocused();
    await expect(page.getByRole("heading", { name: "Bilhetes abertos (2), por prazo" })).toBeVisible();
    await expect(page.getByText("Hotel Alvina Mar · Elétrica · Em manutenção")).toBeVisible();
    await expectAccessible(page);
    await picker(page).click();
    await expect(page.getByRole("listbox", { name: "Bicicletas" }).getByRole("option")).toHaveText([
      "B-04 · São Brás · Elétrica · Disponível",
      "B-117 · Praia da Ribeira · Elétrica · Em uso",
    ]);
  });

  test("só com o teclado escolhe a bicicleta e vê os erros a vermelho, com ícone, junto a cada campo", async ({
    page,
  }) => {
    await fakeBackend(page, { status: 201, json: OPENED });
    await page.goto("/painel/bilhetes");
    await expect(picker(page)).toBeVisible();

    await picker(page).focus();
    await page.keyboard.type("17");
    await page.getByRole("button", { name: "Abrir bilhete" }).click();

    const error = page.getByText("Escolha uma bicicleta da lista.");
    await expect(error).toHaveCSS("color", DANGER);
    await expect(error.locator("svg")).toBeVisible();
    await expect(picker(page)).toHaveCSS("border-top-color", DANGER);
    await expect(picker(page)).toBeFocused();
    await expect(page.getByText("Escolha a severidade.")).toHaveCSS("color", DANGER);
    await expect(page.getByText("Descreva a avaria.")).toHaveCSS("color", DANGER);
    await expect(page.getByRole("textbox", { name: "Descrição da avaria" })).toHaveCSS(
      "border-top-color",
      DANGER,
    );
    await expectAccessible(page);

    await page.keyboard.press("ArrowDown");
    await expectListBelow(page);
    await page.keyboard.press("Enter");
    await expect(picker(page)).toHaveValue("B-17 · Hotel Alvina Mar · Elétrica · Disponível");
    await expect(page.getByRole("listbox")).toBeHidden();
  });

  test("um bilhete repetido mostra o erro sem perder o formulário", async ({ page }) => {
    await fakeBackend(page, { status: 409, json: { status: 409 } });
    await page.goto("/painel/bilhetes");

    await fillTicket(page);

    await expect(page.getByRole("alert")).toHaveText("Esta bicicleta já tem um bilhete aberto.");
    await expect(page.getByRole("textbox", { name: "Descrição da avaria" })).toHaveValue(
      "Travão traseiro não segura",
    );
    await expectAccessible(page);
  });
});

const NIDIA = {
  id: "u-nidia",
  email: "nidia@marazul.test",
  displayName: "Nídia Tavares",
  role: "TECHNICIAN",
  active: true,
};

const ASSIGNED = { ...OPENED, assignee: { id: "u-nidia", name: "Nídia Tavares" } };

async function technicianBackend(page: Page, closing: { status: number; json: object }) {
  let closed = false;
  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => route.fulfill({ json: NIDIA }));
  await page.route("**/api/vehicles", (route) => route.fulfill({ json: FLEET }));
  await page.route("**/api/tickets/mine", (route) => route.fulfill({ json: closed ? [] : [ASSIGNED] }));
  await page.route("**/api/tickets/t2/close", (route) => {
    closed = closing.status === 200;
    return route.fulfill(closing);
  });
}

test.describe("@US-E10-03 fechar bilhete no terreno", () => {
  test("a Nídia fecha a B-17 no cartão e vê a mensagem", async ({ page }) => {
    await technicianBackend(page, {
      status: 200,
      json: { ...ASSIGNED, state: "CLOSED", closedAt: "2026-12-09T12:00:00Z", closedOnTime: true },
    });
    await page.goto("/painel/meus-bilhetes");

    await expect(page.getByRole("heading", { name: "Bilhetes atribuídos (1)" })).toBeVisible();
    await page.getByRole("button", { name: "Fechar bilhete da B-17" }).click();
    await expect(page.getByRole("textbox", { name: "O que fez?" })).toBeFocused();
    await expectAccessible(page);

    await page.getByRole("textbox", { name: "O que fez?" }).fill("Substituí o travão traseiro");
    await page.getByRole("button", { name: "Confirmar fecho" }).click();

    const done = page.getByRole("status").filter({ hasText: "Bilhete da B-17 fechado no prazo." });
    await expect(done).toBeVisible();
    await expect(done).toBeFocused();
    await expect(page.getByRole("heading", { name: "Bilhetes atribuídos (0)" })).toBeVisible();
    await expectAccessible(page);
  });

  test("com o formulário aberto não há deslocamento horizontal", async ({ page }) => {
    await technicianBackend(page, { status: 200, json: ASSIGNED });
    await page.goto("/painel/meus-bilhetes");

    await page.getByRole("button", { name: "Fechar bilhete da B-17" }).click();
    await page.getByRole("textbox", { name: "O que fez?" }).fill("x".repeat(500));
    await page.getByRole("button", { name: "Confirmar fecho" }).scrollIntoViewIfNeeded();

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
    );
    expect(overflow).toBe(false);
  });
});
