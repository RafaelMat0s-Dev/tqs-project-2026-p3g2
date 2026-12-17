import { staffNav } from "./staffNav";
import AxeBuilder from "@axe-core/playwright";
import { expect, type Page } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

const HELENA = {
  id: "h1",
  email: "helena@marazul.test",
  displayName: "Helena Cardoso",
  role: "CLIENT_MANAGER",
  active: true,
};

const CONTRACT_V1 = {
  version: 1,
  effectiveFrom: "1970-01-01T00:00:00Z",
  unlockFeeCents: 100,
  perMinuteCents: 5,
  depositCents: 2500,
  surchargePerMinuteCents: 10,
  surchargeToleranceMinutes: 5,
  surchargeCapCents: 2500,
  slaCriticalHours: 4,
  slaNormalHours: 24,
  slaPlannedHours: 72,
  minimumBatteryPercentage: 25,
  pickupWindowMinutes: 15,
  maxDurationMinutes: 240,
  minimumAge: 16,
  adultAge: 18,
  consumptionHundredthsPerKm: 150,
  consumptionHundredthsPerClimbMeter: 6,
  autonomyMarginTenthsPp: 150,
  returnDeadline: "18:00",
  roundTripSpeedKmh: 15,
};

const BUSINESS = {
  from: "2026-12-01",
  to: "2026-12-15",
  days: 15,
  uses: 45,
  usesPerDay: 3,
  ticketsClosed: 4,
  ticketsOnTime: 3,
  ticketsOnTimePercent: 75,
};

const HUBS = ["hotel-alvina-mar", "praia-da-ribeira", "sao-bras"].map((code, index) => ({
  code,
  name: ["Hotel Alvina Mar", "Praia da Ribeira", "São Brás"][index],
  kind: "HUB",
  latitude: 40.64,
  longitude: -8.65,
  docks: 10,
  freeDocks: 4,
  acceptsReturns: true,
}));

/** Backend simulado da jornada da Helena: o PATCH das regras publica a versão 2 e o histórico passa a mostrá-la. */
async function fakeBackend(page: Page) {
  const state = {
    signedIn: false,
    contract: CONTRACT_V1 as typeof CONTRACT_V1,
    versions: [
      {
        version: 1,
        effectiveFrom: CONTRACT_V1.effectiveFrom,
        publishedAt: "2026-11-01T09:00:00Z",
        author: null,
        changes: [],
        contract: CONTRACT_V1,
      },
    ] as Array<Record<string, unknown>>,
    metricsQuery: null as string | null,
    patch: null as Record<string, unknown> | null,
  };

  await page.clock.setFixedTime(new Date("2026-12-15T09:00:00Z"));
  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) =>
    state.signedIn ? route.fulfill({ json: HELENA }) : route.fulfill({ status: 401, json: { status: 401 } }),
  );
  await page.route("**/api/auth/login", (route) => {
    const body = route.request().postDataJSON() as { email: string };
    expect(body.email).toBe(HELENA.email);
    state.signedIn = true;
    return route.fulfill({ json: HELENA });
  });
  await page.route("**/api/locations", (route) => route.fulfill({ json: HUBS }));
  await page.route("**/api/metrics/business*", (route) => {
    state.metricsQuery = new URL(route.request().url()).search;
    return route.fulfill({ json: BUSINESS });
  });
  await page.route("**/api/contract", (route) => route.fulfill({ json: state.contract }));
  await page.route("**/api/contract/versions", (route) => route.fulfill({ json: state.versions }));
  await page.route("**/api/contract/usage-rules", (route) => {
    const body = route.request().postDataJSON() as { maxDurationMinutes: number };
    state.patch = body;
    const previous = state.contract;
    state.contract = { ...previous, ...body, version: 2 };
    state.versions = [
      {
        version: 2,
        effectiveFrom: "2026-12-15T09:00:00Z",
        publishedAt: "2026-12-15T09:00:00Z",
        author: HELENA.displayName,
        changes: [
          {
            field: "maxDurationMinutes",
            previousValue: String(previous.maxDurationMinutes),
            newValue: String(body.maxDurationMinutes),
          },
        ],
        contract: state.contract,
      },
      ...state.versions,
    ];
    return route.fulfill({ json: state.contract });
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

test.describe("@US-E1-01 @US-E11-01 @US-E2-02 jornada da Helena", () => {
  test("a Helena entra, consulta os indicadores e muda a duração máxima da viagem", async ({ page }) => {
    const backend = await fakeBackend(page);

    await page.goto("/entrar");
    await expectAccessible(page);
    await page.getByLabel("Email profissional").fill(HELENA.email);
    await page.getByLabel("Palavra-passe").fill("uma-palavra-passe-segura");
    await page.getByRole("button", { name: "Entrar" }).click();
    await expect(page).toHaveURL(/\/painel$/);
    await expect(page.getByRole("heading", { level: 1, name: "Olá, Helena" })).toBeVisible();
    await expectAccessible(page);

    await (await staffNav(page)).getByRole("link", { name: "Indicadores" }).click();
    await expect(page).toHaveURL(/\/painel\/indicadores$/);
    await expect(page.getByRole("heading", { level: 1, name: "Indicadores de negócio" })).toBeVisible();
    await expect(
      page.getByRole("heading", { name: "Período: 01/12/2026 a 15/12/2026 (15 dias)" }),
    ).toBeVisible();
    const uses = page.getByRole("region", { name: "Utilizações por dia" });
    await expect(uses.getByText("3", { exact: true })).toBeVisible();
    await expect(uses.getByText("45 utilizações em 15 dias")).toBeVisible();
    const tickets = page.getByRole("region", { name: "Bilhetes resolvidos no prazo" });
    await expect(tickets.getByText(/^75\s%$/)).toBeVisible();
    await expect(tickets.getByText("3 de 4 bilhetes fechados no prazo")).toBeVisible();
    expect(backend.metricsQuery).toBe("?from=2026-12-01&to=2026-12-15");
    await expectAccessible(page);

    await (await staffNav(page)).getByRole("link", { name: "Painel", exact: true }).click();
    await expect(page).toHaveURL(/\/painel$/);
    await expect(page.getByRole("heading", { level: 1, name: "Indicadores de negócio" })).toBeHidden();
    await (await staffNav(page)).getByRole("link", { name: "Regras de uso" }).click();
    await expect(page).toHaveURL(/\/painel\/regras$/);
    await expect(page.getByRole("heading", { level: 1, name: "Regras de uso e histórico" })).toBeVisible();
    const duration = page.getByLabel("Duração máxima da reserva (min)");
    await expect(duration).toHaveValue("240");
    const ruleInputHeights = await page
      .getByRole("form", { name: "Regras de uso" })
      .locator("input")
      .evaluateAll((inputs) => inputs.map((input) => Math.round(input.getBoundingClientRect().height)));
    expect(new Set(ruleInputHeights).size, `alturas dos campos: ${ruleInputHeights.join(", ")}`).toBe(1);
    await expectAccessible(page);

    await duration.fill("180");
    await page.getByRole("button", { name: "Guardar regras" }).click();

    await expect(page.getByRole("status").filter({ hasText: "Versão 2 publicada." })).toHaveText(
      "Versão 2 publicada. Só se aplica às reservas criadas depois.",
    );
    expect(backend.patch).toMatchObject({ maxDurationMinutes: 180 });
    await expect(duration).toHaveValue("180");
    const history = page.getByRole("list", { name: "Versões do contrato" });
    await expect(history.getByRole("heading", { name: "Versão 2" })).toBeVisible();
    await expect(history.getByText("Duração máxima da reserva: 240 min para 180 min")).toBeVisible();
    await expect(history.getByRole("heading", { name: "Versão 1" })).toBeVisible();
    await expectAccessible(page);
  });
});
