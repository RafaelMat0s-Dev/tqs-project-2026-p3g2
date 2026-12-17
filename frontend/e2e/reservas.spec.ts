import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, type Route } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];
const HUB = "hotel-alvina-mar";
const RESERVE_PATH = `/hubs/${HUB}/bicicletas/v17/reservar-mais-tarde`;
const BIKES = [{ id: "v17", code: "B-17", type: "E_BIKE", batteryPercentage: 80 }];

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

const TERMS = { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 };

function problem(route: Route, status: number, body: Record<string, unknown>) {
  return route.fulfill({
    status,
    contentType: "application/problem+json",
    body: JSON.stringify({ status, ...body }),
  });
}

async function signInAsGuest(page: Page, name: string) {
  await page.addInitScript((guest) => {
    sessionStorage.setItem(
      "marazul.session",
      JSON.stringify({
        token: "t1",
        guestId: guest.toLowerCase(),
        name: guest,
        expiresAt: "2999-01-01T00:00:00Z",
      }),
    );
  }, name);
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => problem(route, 401, {}));
  await page.route("**/api/bookings/terms", (route) => route.fulfill({ json: TERMS }));
}

async function reserveFor(page: Page, day: string, time: string) {
  await page.goto(RESERVE_PATH);
  await page.getByLabel("Dia").fill(day);
  await page.getByLabel("Hora").fill(time);
  await page.getByRole("button", { name: "Confirmar reserva" }).click();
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

test.describe("@US-E6-03 reservar para mais tarde", () => {
  test("a Marta confirma uma reserva futura e cancela a mesma reserva na lista", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    let sent: Record<string, string> | undefined;
    let active = false;
    await page.route("**/api/bookings", async (route) => {
      expect(route.request().method()).toBe("POST");
      sent = route.request().postDataJSON();
      active = true;
      await route.fulfill({ status: 201, json: BOOKING });
    });
    await page.route("**/api/bookings/mine", (route) => route.fulfill({ json: active ? [BOOKING] : [] }));
    await page.route("**/api/bookings/b1", (route) => {
      expect(active).toBe(true);
      expect(route.request().method()).toBe("DELETE");
      active = false;
      return route.fulfill({
        json: { ...BOOKING, status: "CANCELLED", cancelledAt: "2026-12-04T09:00:00Z" },
      });
    });

    await reserveFor(page, "2999-12-05", "10:00");

    await expect(page.getByRole("heading", { name: "Reserva confirmada." })).toBeFocused();
    await expect(
      page.getByText("A bicicleta B-17 fica reservada das 10:00 às 14:00 de 05/12."),
    ).toBeVisible();
    await expect(page.getByText("Caução de 25,00 € pré-autorizada.")).toBeVisible();
    await expect(page.getByRole("link", { name: "Ver as minhas reservas" })).toBeVisible();
    expect(sent).toEqual({
      vehicleId: "v17",
      startsAt: "2999-12-05T10:00:00.000Z",
      paymentMethod: "tok_visa",
    });
    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);

    await page.getByRole("link", { name: "Ver as minhas reservas" }).click();
    const item = page.getByRole("listitem").filter({ hasText: "B-17" });
    await expect(item).toContainText("Hotel Alvina Mar");
    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);
    await item.getByRole("button", { name: "Cancelar reserva" }).click();
    await expect(page.getByRole("alertdialog", { name: "Cancelar a reserva da B-17?" })).toBeVisible();
    await expectNoViolations(page);
    await page.getByRole("button", { name: "Sim, cancelar" }).click();
    await expect(page.getByText("Reserva cancelada. A caução foi libertada.")).toBeVisible();
    await expect(page.getByText("Ainda não tem reservas.")).toBeVisible();
    await expectNoViolations(page);
  });

  test("o Pedro recebe 409 BR7 e fica no formulário", async ({ page }) => {
    await signInAsGuest(page, "Pedro");
    await page.route("**/api/bookings", (route) =>
      problem(route, 409, { rule: "BR7", detail: "A bicicleta já está reservada nesse período." }),
    );

    await reserveFor(page, "2999-12-05", "10:00");

    await expect(page.getByRole("alert")).toHaveText(
      "Esta bicicleta já está reservada nesse período. Escolha outra hora ou outra bicicleta.",
    );
    await expect(page.getByRole("button", { name: "Confirmar reserva" })).toBeEnabled();
    await expectNoViolations(page);
  });

  test("a caução recusada mostra BR9", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    await page.route("**/api/bookings", (route) => problem(route, 422, { rule: "BR9" }));

    await reserveFor(page, "2999-12-05", "10:00");

    await expect(page.getByRole("alert")).toHaveText("A pré-autorização da caução foi recusada.");
  });

  test("o formulário não tem violações de acessibilidade nem deslocamento horizontal", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    await page.goto(RESERVE_PATH);
    await expect(page.getByRole("heading", { name: "Reservar para mais tarde" })).toBeVisible();

    await expectNoViolations(page);
    await expectNoHorizontalScroll(page);
  });

  test("a pesquisa liga cada bicicleta à reserva para mais tarde", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    await page.route("**/api/hubs/*/vehicles*", (route) => route.fulfill({ json: BIKES }));

    await page.goto(`/hubs/${HUB}/bicicletas`);
    await page.getByRole("link", { name: "Reservar para mais tarde" }).click();

    await expect(page).toHaveURL(new RegExp(`${RESERVE_PATH}$`));
    await expect(page.getByLabel("Dia")).toBeVisible();
  });
});

test.describe("@US-E6-03 as minhas reservas e cancelamento", () => {
  test("o Não mantém a reserva", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    await page.route("**/api/bookings/mine", (route) => route.fulfill({ json: [BOOKING] }));

    await page.goto("/reservas");
    await page.getByRole("button", { name: "Cancelar reserva" }).click();
    await page.getByRole("button", { name: "Não" }).click();

    await expect(page.getByRole("alertdialog")).toHaveCount(0);
    await expect(page.getByRole("button", { name: "Cancelar reserva" })).toBeFocused();
  });

  test("um 409 no cancelamento explica que já não pode ser cancelada", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    await page.route("**/api/bookings/mine", (route) => route.fulfill({ json: [BOOKING] }));
    await page.route("**/api/bookings/b1", (route) => problem(route, 409, { rule: "RESERVATION_LIFECYCLE" }));

    await page.goto("/reservas");
    await page.getByRole("button", { name: "Cancelar reserva" }).click();
    await page.getByRole("button", { name: "Sim, cancelar" }).click();

    await expect(page.getByRole("alert")).toHaveText(
      "Esta reserva já não pode ser cancelada: a viagem já começou ou o prazo terminou.",
    );
  });

  test("uma reserva com a janela aberta tem Desbloquear", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    const startsAt = Date.now() - 60_000;
    const open = {
      ...BOOKING,
      startsAt: new Date(startsAt).toISOString(),
      expiresAt: new Date(startsAt + TERMS.pickupWindowMinutes * 60_000).toISOString(),
    };
    await page.route("**/api/bookings/mine", (route) => route.fulfill({ json: [open] }));

    await page.goto("/reservas");

    await expect(page.getByRole("link", { name: "Desbloquear" })).toHaveAttribute(
      "href",
      "/reservas/b1/desbloquear",
    );
  });

  test("sem reservas mostra o estado vazio", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    await page.route("**/api/bookings/mine", (route) => route.fulfill({ json: [] }));

    await page.goto("/reservas");

    await expect(page.getByText("Ainda não tem reservas.")).toBeVisible();
    await expectNoViolations(page);
  });

  test("a navegação global liga às minhas reservas", async ({ page }) => {
    await signInAsGuest(page, "Marta");
    await page.route("**/api/bookings/mine", (route) => route.fulfill({ json: [] }));

    await page.goto("/");
    await page.getByRole("button", { name: "Conta de Marta" }).click();
    await expectNoHorizontalScroll(page);
    await page.locator("#globalnav-conta").getByRole("link", { name: "As minhas reservas" }).click();

    await expect(page).toHaveURL(/\/reservas$/);
  });
});
