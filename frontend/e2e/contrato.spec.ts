import AxeBuilder from "@axe-core/playwright";
import { expect, type Page } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

const ACCOUNTS = {
  "sofia@marazul.test": {
    id: "s1",
    email: "sofia@marazul.test",
    displayName: "Sofia Andrade",
    role: "ADMINISTRATOR",
    active: true,
  },
  "helena@marazul.test": {
    id: "h1",
    email: "helena@marazul.test",
    displayName: "Helena Cardoso",
    role: "CLIENT_MANAGER",
    active: true,
  },
  "rui@marazul.test": {
    id: "r1",
    email: "rui@marazul.test",
    displayName: "Rui Sampaio",
    role: "COORDINATOR",
    active: true,
  },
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
  minimumAge: 16,
  adultAge: 18,
  consumptionHundredthsPerKm: 150,
  consumptionHundredthsPerClimbMeter: 6,
  autonomyMarginTenthsPp: 150,
};

interface Published {
  body?: Record<string, unknown>;
  csrf?: string;
}

async function fakeBackend(page: Page, publish: { status: number; json?: Record<string, unknown> }) {
  let signedIn: (typeof ACCOUNTS)[keyof typeof ACCOUNTS] | undefined;
  const published: Published = {};

  await page.clock.setFixedTime(new Date("2026-12-15T09:00:00Z"));
  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) =>
    signedIn ? route.fulfill({ json: signedIn }) : route.fulfill({ status: 401, json: { status: 401 } }),
  );
  await page.route("**/api/auth/login", async (route) => {
    const { email } = route.request().postDataJSON() as { email: keyof typeof ACCOUNTS };
    signedIn = ACCOUNTS[email];
    await route.fulfill({ json: signedIn });
  });
  await page.route("**/api/vehicles", (route) => route.fulfill({ json: [] }));
  await page.route("**/api/contract", async (route) => {
    if (route.request().method() === "PUT") {
      published.body = route.request().postDataJSON() as Record<string, unknown>;
      published.csrf = (await route.request().headerValue("X-XSRF-TOKEN")) ?? undefined;
      await route.fulfill({
        status: publish.status,
        contentType: publish.status < 400 ? "application/json" : "application/problem+json",
        body: JSON.stringify(publish.json ?? { ...CONTRACT_V1, ...published.body, version: 2 }),
      });
      return;
    }
    await route.fulfill({ json: CONTRACT_V1 });
  });
  return published;
}

async function expectAccessible(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  expect(results.violations).toEqual([]);
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(overflow).toBe(false);
}

async function openContractAs(page: Page, email: keyof typeof ACCOUNTS) {
  await page.goto("/entrar");
  await page.getByLabel("Email profissional").fill(email);
  await page.getByLabel("Palavra-passe").fill("uma-palavra-passe-segura");
  await page.getByRole("button", { name: "Entrar" }).click();
  await expect(page.getByRole("heading", { level: 1, name: /^Olá/ })).toBeVisible();
  await page.goto("/painel/contrato");
  await expect(page.getByText(/^Versão 1/)).toBeVisible();
}

test.describe("@US-E2-01 publicar uma nova versão do contrato", () => {
  test("a Sofia publica a versão 2 com 0,08 € por minuto a partir de amanhã", async ({ page }) => {
    const published = await fakeBackend(page, { status: 201 });
    await openContractAs(page, "sofia@marazul.test");

    const form = page.getByRole("form", { name: "Publicar nova versão" });
    await expect(form.getByLabel("Preço por minuto (€)")).toHaveValue("0,05");
    await expectAccessible(page);

    await form.getByLabel("Preço por minuto (€)").fill("0,08");
    await form.getByLabel("Entra em vigor (hora de Lisboa)").fill("2026-12-16T10:00");
    await form.getByRole("button", { name: "Publicar nova versão" }).click();

    await expect(page.getByRole("status")).toHaveText(/^Versão 2 publicada\./);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Nova versão do contrato");
    await expect(
      page.getByText("Preço por minuto", { exact: true }).locator("xpath=following-sibling::dd"),
    ).toHaveText(/0,08\s€/);
    expect(published.csrf).toBe("csrf");
    expect(published.body).toMatchObject({
      perMinuteCents: 8,
      consumptionHundredthsPerKm: 150,
      autonomyMarginTenthsPp: 150,
      depositCents: 2500,
      minimumAge: 16,
      adultAge: 18,
      effectiveFrom: "2026-12-16T10:00:00.000Z",
    });
    await expectAccessible(page);
  });

  test("os erros do cliente e da regra BR10 aparecem em português", async ({ page }) => {
    const published = await fakeBackend(page, {
      status: 422,
      json: {
        status: 422,
        rule: "BR10",
        detail: "A nova versão do contrato tem de entrar em vigor depois da versão 1.",
      },
    });
    await openContractAs(page, "sofia@marazul.test");
    const form = page.getByRole("form", { name: "Publicar nova versão" });

    await form.getByLabel("Bateria mínima para reservar (%)").fill("101");
    await form.getByRole("button", { name: "Publicar nova versão" }).click();
    await expect(page.getByRole("alert")).toHaveText("Corrija os campos assinalados.");
    await expect(form.getByLabel("Bateria mínima para reservar (%)")).toHaveAttribute("aria-invalid", "true");
    expect(published.body).toBeUndefined();
    await expectAccessible(page);

    await form.getByLabel("Bateria mínima para reservar (%)").fill("25");
    await form.getByLabel("Entra em vigor (hora de Lisboa)").fill("2026-12-16T10:00");
    await form.getByRole("button", { name: "Publicar nova versão" }).click();
    await expect(page.getByRole("alert")).toHaveText(
      "A nova versão do contrato tem de entrar em vigor depois da versão 1. (regra BR10)",
    );
    await expectAccessible(page);
  });

  test("o Rui consulta o contrato sem formulário de publicação", async ({ page }) => {
    await fakeBackend(page, { status: 201 });
    await openContractAs(page, "rui@marazul.test");

    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Contrato em vigor");
    await expect(
      page.getByText("Idade mínima para reservar", { exact: true }).locator("xpath=following-sibling::dd"),
    ).toHaveText("16 anos");
    await expect(page.getByRole("form", { name: "Publicar nova versão" })).toHaveCount(0);
    await expectAccessible(page);
  });

  test("a Sofia recebe «Sem permissão para publicar» quando o servidor recusa o PUT", async ({ page }) => {
    await fakeBackend(page, { status: 403, json: { status: 403 } });
    await openContractAs(page, "sofia@marazul.test");
    const form = page.getByRole("form", { name: "Publicar nova versão" });

    await form.getByLabel("Entra em vigor (hora de Lisboa)").fill("2026-12-16T10:00");
    await form.getByRole("button", { name: "Publicar nova versão" }).click();

    await expect(page.getByRole("alert")).toContainText("Sem permissão para publicar");
    await expectAccessible(page);
  });

  test("a Helena consulta o contrato e não vê o formulário", async ({ page }) => {
    await fakeBackend(page, { status: 403, json: { status: 403 } });
    await openContractAs(page, "helena@marazul.test");

    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Contrato em vigor");
    await expect(page.getByRole("form", { name: "Publicar nova versão" })).toHaveCount(0);
    await expectAccessible(page);
  });
});
