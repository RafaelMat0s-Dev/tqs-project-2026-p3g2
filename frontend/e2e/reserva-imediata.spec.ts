import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, type Route } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];
const HUB = "hotel-alvina-mar";
const SEARCH_PATH = `/hubs/${HUB}/bicicletas`;
const BIKES = [{ id: "v17", code: "B-17", type: "E_BIKE", batteryPercentage: 80 }];
const TERMS = { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 };

const BOOKING = {
  id: "b1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  hubId: HUB,
  status: "RESERVED",
  startsAt: "2999-12-05T10:00:00Z",
  expiresAt: "2999-12-05T10:15:00Z",
  endsAt: "2999-12-05T14:00:00Z",
  depositCents: 2500,
  cancelledAt: null,
};

function problem(route: Route, status: number, body: Record<string, unknown>) {
  return route.fulfill({
    status,
    contentType: "application/problem+json",
    body: JSON.stringify({ status, ...body }),
  });
}

async function signInAsMartaWithBikes(page: Page) {
  await page.addInitScript(() => {
    sessionStorage.setItem(
      "marazul.session",
      JSON.stringify({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" }),
    );
  });
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => problem(route, 401, {}));
  await page.route("**/api/hubs/*/vehicles*", (route) => route.fulfill({ json: BIKES }));
  await page.route("**/api/bookings/terms", (route) => route.fulfill({ json: TERMS }));
}

async function openConfirmation(page: Page) {
  await page.goto(SEARCH_PATH);
  await page.getByRole("button", { name: "Reservar agora a B-17" }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Reservar a B-17" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Confirmar reserva" })).toBeVisible();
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

test.describe("@US-E6-02 reserva imediata", () => {
  test("a Marta reserva a B-17 e vê até quando levantar a bicicleta", async ({ page }) => {
    await signInAsMartaWithBikes(page);
    await page.route("**/api/bookings", (route) => route.fulfill({ status: 201, json: BOOKING }));
    await page.route("**/api/bookings/b1", (route) => route.fulfill({ json: BOOKING }));

    await openConfirmation(page);
    await page.getByRole("button", { name: "Confirmar reserva" }).click();

    await expect(page).toHaveURL(/\/reservas\/b1$/);
    await expect(page.getByRole("heading", { level: 1, name: "B-17 reservada" })).toBeVisible();
    await expect(page.getByText(/levante a bicicleta até \d{2}:\d{2}/)).toBeVisible();
    await expect(page.getByText("Caução de 25,00 € pré-autorizada")).toBeVisible();
    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);
  });

  test("uma reserva já ativa mostra a mensagem do servidor (BR8)", async ({ page }) => {
    await signInAsMartaWithBikes(page);
    await page.route("**/api/bookings", (route) => problem(route, 422, { rule: "BR8" }));

    await openConfirmation(page);
    await page.getByRole("button", { name: "Confirmar reserva" }).click();

    await expect(page.getByRole("alert")).toHaveText("Já tem uma reserva ou viagem ativa (BR8).");
    await expect(page.getByRole("button", { name: "Confirmar reserva" })).toBeEnabled();
  });

  test("a confirmação não tem violações de acessibilidade nem deslocamento horizontal", async ({ page }) => {
    await signInAsMartaWithBikes(page);

    await openConfirmation(page);

    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);
  });
});
