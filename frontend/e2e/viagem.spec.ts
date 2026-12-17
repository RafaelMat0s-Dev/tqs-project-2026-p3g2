import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, type Route } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];
const WARNING_TIMEOUT_MS = 5000;
const POLLS_TIMEOUT_MS = 10000;
const POLLS_AFTER_WARNING = 3;
const WARNING_TEXT = "Atenção: a carga já não chega para regressar.";
const ORIGIN_HUB = "hotel-alvina-mar";

const TERMS = { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 };

const BOOKING = {
  id: "b1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  hubId: ORIGIN_HUB,
  status: "RESERVED",
  startsAt: new Date(Date.now() - 60_000).toISOString(),
  expiresAt: new Date(Date.now() + 14 * 60_000).toISOString(),
  endsAt: "2999-01-01T04:00:00Z",
  depositCents: 2500,
  cancelledAt: null,
};

function location(code: string, name: string, kind: "HUB" | "POINT_OF_INTEREST") {
  const hub = kind === "HUB";
  return {
    code,
    name,
    kind,
    latitude: 40.64,
    longitude: -8.65,
    docks: hub ? 10 : 0,
    freeDocks: hub ? 4 : 0,
    acceptsReturns: hub,
  };
}

const LOCATIONS = [
  location(ORIGIN_HUB, "Hotel Alvina Mar", "HUB"),
  location("sao-bras", "São Brás", "HUB"),
  location("miradouro", "Miradouro", "POINT_OF_INTEREST"),
];

function trip(destinationCode: string, withWarning: boolean) {
  return {
    id: "t1",
    reservationId: BOOKING.id,
    vehicleId: "v17",
    vehicleCode: "B-17",
    startedAt: "2026-12-01T15:17:00Z",
    originHubCode: ORIGIN_HUB,
    destinationCode,
    returnRequiredPercentage: withWarning ? 24.3 : null,
    returnWarning: withWarning ? { issuedAt: "2026-12-01T15:25:00Z", batteryPercentage: 24 } : null,
  };
}

function problem(route: Route, status: number) {
  return route.fulfill({ status, contentType: "application/problem+json", body: JSON.stringify({ status }) });
}

async function signInAsMarta(page: Page) {
  await page.addInitScript(() => {
    sessionStorage.setItem(
      "marazul.session",
      JSON.stringify({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" }),
    );
  });
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => problem(route, 401));
  await page.route("**/api/bookings/b1", (route) => route.fulfill({ json: BOOKING }));
  await page.route("**/api/bookings/terms", (route) => route.fulfill({ json: TERMS }));
  await page.route("**/api/locations", (route) => route.fulfill({ json: LOCATIONS }));
}

async function serveTrip(page: Page, destinationCode: string, warningFromPoll: number | null) {
  let polls = 0;
  await page.route("**/api/trips", (route) =>
    route.fulfill({ status: 201, json: trip(destinationCode, false) }),
  );
  await page.route("**/api/trips/t1", (route) => {
    polls += 1;
    const warned = warningFromPoll !== null && polls >= warningFromPoll;
    return route.fulfill({ json: trip(destinationCode, warned) });
  });
  return () => polls;
}

async function unlockTo(page: Page, destination: string) {
  await page.goto(`/reservas/${BOOKING.id}/desbloquear`);
  await page.getByLabel("Para onde vai?").selectOption(destination);
  await page.getByRole("button", { name: "Desbloquear bicicleta" }).click();
  await expect(page).toHaveURL(/\/viagens\/t1$/);
  await expect(page.getByRole("heading", { level: 1, name: "Viagem em curso" })).toBeVisible();
}

async function expectNoViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  expect(results.violations).toEqual([]);
}

async function expectNoHorizontalScroll(page: Page) {
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(overflow).toBe(false);
}

test.describe("@US-E7-03 aviso de carga em viagem", () => {
  test("a Marta escolhe o miradouro, desbloqueia e vê o aviso em menos de 5 s", async ({ page }) => {
    await signInAsMarta(page);
    await serveTrip(page, "miradouro", 2);

    await unlockTo(page, "miradouro");

    await expect(
      page
        .getByText("Destino", { exact: true })
        .locator("xpath=following-sibling::dd")
        .filter({ hasText: "Miradouro" }),
    ).toBeVisible();
    await expect(page.getByRole("alert")).toContainText(WARNING_TEXT, { timeout: WARNING_TIMEOUT_MS });
    await expect(page.getByRole("alert")).toContainText(
      "A bateria está a 24 % e o regresso ao hub de origem (Hotel Alvina Mar) precisa de 24,3 % (inclui a margem de segurança). Volte agora.",
    );
    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);
  });

  test("o aviso aparece uma só vez", async ({ page }) => {
    await signInAsMarta(page);
    const polls = await serveTrip(page, "miradouro", 2);

    await unlockTo(page, "miradouro");
    await expect(page.getByRole("alert")).toContainText(WARNING_TEXT, { timeout: WARNING_TIMEOUT_MS });
    await expect.poll(polls, { timeout: POLLS_TIMEOUT_MS }).toBeGreaterThanOrEqual(POLLS_AFTER_WARNING);

    await expect(page.getByRole("alert")).toHaveCount(1);
    await expect(page.getByText(WARNING_TEXT)).toHaveCount(1);
  });

  test("um destino com hub não mostra o aviso", async ({ page }) => {
    await signInAsMarta(page);
    const polls = await serveTrip(page, "sao-bras", null);

    await unlockTo(page, "sao-bras");
    await expect.poll(polls, { timeout: POLLS_TIMEOUT_MS }).toBeGreaterThanOrEqual(2);

    await expect(
      page
        .getByText("Destino", { exact: true })
        .locator("xpath=following-sibling::dd")
        .filter({ hasText: "São Brás" }),
    ).toBeVisible();
    await expect(page.getByRole("alert")).toBeEmpty();
    await expect(page.getByText(WARNING_TEXT)).toHaveCount(0);
    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);
  });

  test("o desbloqueio não tem violações de acessibilidade nem deslocamento horizontal", async ({ page }) => {
    await signInAsMarta(page);

    await page.goto(`/reservas/${BOOKING.id}/desbloquear`);
    await expect(page.getByLabel("Para onde vai?")).toBeVisible();

    await expect(page.getByRole("option", { name: "Hotel Alvina Mar" })).toHaveCount(0);
    await expect(page.getByRole("option", { name: "Miradouro (sem hub)" })).toHaveCount(1);
    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);
  });
});
