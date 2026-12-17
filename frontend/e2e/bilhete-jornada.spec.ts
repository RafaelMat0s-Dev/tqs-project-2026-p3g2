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

const NIDIA = {
  id: "u-nidia",
  email: "nidia@marazul.test",
  displayName: "Nídia Tavares",
  role: "TECHNICIAN",
  active: true,
};

const CONTRACT = {
  version: 1,
  effectiveFrom: "1970-01-01T00:00:00Z",
  slaCriticalHours: 4,
  slaNormalHours: 24,
  slaPlannedHours: 72,
};

const B17 = {
  id: "B-17",
  code: "B-17",
  type: "E_BIKE",
  baseHubCode: "hotel-alvina-mar",
  status: "AVAILABLE",
  batteryPercentage: 80,
  lastReadingAt: null,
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
  assignee: null as { id: string; name: string } | null,
};

const HOTEL = {
  code: "hotel-alvina-mar",
  name: "Hotel Alvina Mar",
  kind: "HUB",
  latitude: 40.64,
  longitude: -8.65,
  docks: 10,
  freeDocks: 4,
  acceptsReturns: true,
};

/** Backend simulado partilhado pelo Rui e pela Nídia: o bilhete que o Rui abre e atribui é o que a Nídia vê. */
async function fakeBackend(page: Page) {
  const state = {
    session: RUI,
    ticket: null as typeof OPENED | null,
    closed: false,
    resolution: null as string | null,
  };
  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => route.fulfill({ json: state.session }));
  await page.route("**/api/contract", (route) => route.fulfill({ json: CONTRACT }));
  await page.route("**/api/alerts", (route) => route.fulfill({ json: [] }));
  await page.route("**/api/locations", (route) => route.fulfill({ json: [HOTEL] }));
  await page.route("**/api/vehicles/low-battery-threshold", (route) =>
    route.fulfill({ json: { minimumBatteryPercentage: 25 } }),
  );
  await page.route("**/api/vehicles", (route) =>
    route.fulfill({ json: [state.ticket && !state.closed ? { ...B17, status: "MAINTENANCE" } : B17] }),
  );
  await page.route("**/api/tickets/technicians", (route) =>
    route.fulfill({ json: [{ id: NIDIA.id, name: NIDIA.displayName }] }),
  );
  await page.route("**/api/tickets/*/assignee", (route) => {
    const body = route.request().postDataJSON() as { technicianId: string };
    expect(body.technicianId).toBe(NIDIA.id);
    state.ticket = { ...state.ticket!, assignee: { id: NIDIA.id, name: NIDIA.displayName } };
    return route.fulfill({ json: state.ticket });
  });
  await page.route("**/api/tickets/*/close", (route) => {
    const body = route.request().postDataJSON() as { resolution: string };
    state.resolution = body.resolution;
    state.closed = true;
    return route.fulfill({
      json: { ...state.ticket, state: "CLOSED", closedOnTime: true, resolution: body.resolution },
    });
  });
  await page.route("**/api/tickets/mine", (route) =>
    route.fulfill({
      json: state.ticket?.assignee?.id === state.session.id && !state.closed ? [state.ticket] : [],
    }),
  );
  await page.route("**/api/tickets", (route) => {
    if (route.request().method() === "POST") {
      state.ticket = { ...OPENED };
      return route.fulfill({ status: 201, json: state.ticket });
    }
    return route.fulfill({ json: state.ticket ? [state.ticket] : [] });
  });
  return state;
}

async function expectAccessible(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  expect(results.violations).toEqual([]);
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(overflow).toBe(false);
}

async function ruiOpensTheB17Ticket(page: Page) {
  await page.goto("/painel");
  await (await staffNav(page)).getByRole("link", { name: "Bilhetes de manutenção" }).click();
  const picker = page.getByRole("combobox", { name: "Bicicleta" });
  await picker.fill("17");
  await page.getByRole("option", { name: /^B-17 ·/ }).click();
  await page.getByRole("radio", { name: /Crítica/ }).check();
  await page.getByRole("textbox", { name: "Descrição da avaria" }).fill("Travão traseiro não segura");
  await page.getByRole("button", { name: "Abrir bilhete" }).click();
  await expect(page.getByRole("status").filter({ hasText: "Bilhete aberto para a B-17" })).toBeVisible();
}

async function ruiAssignsTheB17TicketToNidia(page: Page) {
  const card = openTicketCard(page);
  await card.getByLabel("Técnico", { exact: true }).selectOption({ label: "Nídia Tavares" });
  await card.getByRole("button", { name: "Atribuir" }).click();
  await expect(card.getByRole("status")).toHaveText("Bilhete da B-17 atribuído a Nídia Tavares.");
}

function openTicketCard(page: Page) {
  return page
    .getByRole("list", { name: "Bilhetes abertos" })
    .getByRole("listitem")
    .filter({ hasText: "B-17" });
}

test.describe("@US-E10-01 @US-E10-02 jornada do bilhete do Rui à Nídia", () => {
  test("o Rui abre um bilhete, atribui-o à Nídia e a Nídia vê-o nos seus bilhetes", async ({ page }) => {
    const backend = await fakeBackend(page);

    await ruiOpensTheB17Ticket(page);

    const card = openTicketCard(page);
    await expect(card.getByText("Técnico: Sem técnico")).toBeVisible();
    await card.getByLabel("Técnico", { exact: true }).selectOption({ label: "Nídia Tavares" });
    await card.getByRole("button", { name: "Atribuir" }).click();
    const assigned = card.getByRole("status");
    await expect(assigned).toHaveText("Bilhete da B-17 atribuído a Nídia Tavares.");
    await expect(assigned).toBeFocused();
    await expect(card.getByText("Técnico: Nídia Tavares")).toBeVisible();
    await expectAccessible(page);

    backend.session = NIDIA;
    await page.goto("/painel");
    await expect(page.getByRole("heading", { level: 1, name: "Olá, Nídia" })).toBeVisible();
    await (await staffNav(page)).getByRole("link", { name: "Os meus bilhetes" }).click();

    await expect(page.getByRole("heading", { level: 1, name: "Os meus bilhetes" })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Bilhetes atribuídos (1)" })).toBeVisible();
    const mine = page.getByRole("list", { name: "Bilhetes atribuídos" }).getByRole("listitem");
    await expect(mine).toHaveCount(1);
    await expect(mine.getByRole("heading", { name: "B-17" })).toBeVisible();
    await expect(mine.getByText("Travão traseiro não segura")).toBeVisible();
    await expect(mine.getByText("Hotel Alvina Mar · Elétrica")).toBeVisible();
    await expectAccessible(page);
  });

  test("a Nídia sem bilhetes atribuídos vê a lista vazia", async ({ page }) => {
    const backend = await fakeBackend(page);
    backend.session = NIDIA;

    await page.goto("/painel/meus-bilhetes");

    await expect(page.getByRole("heading", { name: "Bilhetes atribuídos (0)" })).toBeVisible();
    await expect(page.getByText("Não tem bilhetes atribuídos.")).toBeVisible();
    await expectAccessible(page);
  });

  test("a Nídia fecha o bilhete e a B-17 volta a ficar disponível", async ({ page }) => {
    const backend = await fakeBackend(page);
    await ruiOpensTheB17Ticket(page);
    await ruiAssignsTheB17TicketToNidia(page);

    backend.session = NIDIA;
    await page.goto("/painel/meus-bilhetes");
    const mine = page.getByRole("list", { name: "Bilhetes atribuídos" }).getByRole("listitem");
    await expect(mine).toHaveCount(1);
    await mine.getByRole("button", { name: "Fechar bilhete da B-17" }).click();
    await mine.getByLabel("O que fez?").fill("Substituído o travão traseiro");
    await expectAccessible(page);
    await mine.getByRole("button", { name: "Confirmar fecho" }).click();

    const closed = page.getByRole("status").filter({ hasText: "Bilhete da B-17 fechado" });
    await expect(closed).toHaveText("Bilhete da B-17 fechado no prazo.");
    expect(backend.resolution).toBe("Substituído o travão traseiro");
    await expect(page.getByRole("heading", { name: "Bilhetes atribuídos (0)" })).toBeVisible();
    await expect(page.getByText("Não tem bilhetes atribuídos.")).toBeVisible();
    await expectAccessible(page);

    await page.getByRole("link", { name: "Voltar ao painel" }).click();
    await (await staffNav(page)).getByRole("link", { name: "Frota", exact: true }).click();
    await expect(page.getByRole("heading", { level: 1, name: "Painel da frota" })).toBeVisible();
    const row = page.getByRole("row").filter({ hasText: "B-17" });
    await expect(row.getByText("Disponível", { exact: true })).toBeVisible();
    await expectAccessible(page);
  });
});
