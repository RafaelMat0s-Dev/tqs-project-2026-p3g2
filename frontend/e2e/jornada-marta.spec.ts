import AxeBuilder from "@axe-core/playwright";
import { expect, type Page } from "@playwright/test";
import { closeTripAsOperator, expectTripInHistory } from "./journeySteps";
import { mockStaffSession, test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];
const ORIGIN_HUB = "hotel-alvina-mar";

const SESSION = { token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" };
const BIKES = [{ id: "v17", code: "B-17", type: "E_BIKE", batteryPercentage: 80 }];
const TERMS = { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 };

const BOOKING = {
  id: "b1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  hubId: ORIGIN_HUB,
  status: "RESERVED",
  startsAt: new Date(Date.now() - 60_000).toISOString(),
  expiresAt: "2999-01-01T00:00:00Z",
  endsAt: "2999-01-01T04:00:00Z",
  depositCents: 2500,
  cancelledAt: null,
};

function location(code: string, name: string) {
  return {
    code,
    name,
    kind: "HUB",
    latitude: 40.64,
    longitude: -8.65,
    docks: 10,
    freeDocks: 4,
    acceptsReturns: true,
  };
}

const LOCATIONS = [
  location(ORIGIN_HUB, "Hotel Alvina Mar"),
  location("praia-da-ribeira", "Praia da Ribeira"),
  location("sao-bras", "São Brás"),
];

const TRIP = {
  id: "t1",
  reservationId: BOOKING.id,
  vehicleId: "v17",
  vehicleCode: "B-17",
  startedAt: "2026-12-15T15:17:00Z",
  originHubCode: ORIGIN_HUB,
  destinationCode: "sao-bras",
  returnRequiredPercentage: null,
  returnWarning: null,
};

// 12 min 30 s: desbloqueio 1,00 € + 13 minutos iniciados a 0,05 € = 1,65 €.
const TRIP_RETURN = {
  tripId: "t1",
  hubCode: "sao-bras",
  startedAt: TRIP.startedAt,
  endedAt: "2026-12-15T15:29:30Z",
  durationSeconds: 750,
  contractVersion: 1,
  chargedMinutes: 13,
  unlockFeeCents: 100,
  timeCents: 65,
  surchargeMinutes: 0,
  surchargeCents: 0,
  chargeCents: 165,
  settlement: {
    depositCents: 2500,
    capturedCents: 165,
    releasedCents: 2335,
    extraCents: 0,
    status: "CAPTURED",
    retrying: false,
  },
};

/** Backend simulado da jornada da Marta: a viagem só ganha devolução depois do POST /return. */
async function fakeBackend(page: Page, fullHub = false) {
  const state = {
    tripReturn: null as (Omit<typeof TRIP_RETURN, "hubCode"> & { hubCode: string | null }) | null,
    guestCode: null as string | null,
    booked: false,
  };
  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => route.fulfill({ status: 401, json: { status: 401 } }));
  await page.route("**/api/auth/guest", (route) => {
    state.guestCode = (route.request().postDataJSON() as { code: string }).code;
    return route.fulfill({ json: SESSION });
  });
  await page.route("**/api/locations", (route) =>
    route.fulfill({
      json: fullHub
        ? LOCATIONS.map((hub) => (hub.code === "praia-da-ribeira" ? { ...hub, freeDocks: 0 } : hub))
        : LOCATIONS,
    }),
  );
  await page.route("**/api/guests/me/stay", (route) =>
    route.fulfill({ json: { me: { id: "marta", adult: true }, occupants: [] } }),
  );
  await page.route("**/api/hubs/*/vehicles*", (route) => route.fulfill({ json: BIKES }));
  await page.route("**/api/bookings/terms", (route) => route.fulfill({ json: TERMS }));
  await page.route("**/api/bookings", (route) => {
    state.booked = true;
    return route.fulfill({ status: 201, json: BOOKING });
  });
  await page.route("**/api/bookings/mine", (route) => route.fulfill({ json: state.booked ? [BOOKING] : [] }));
  await page.route("**/api/bookings/b1", (route) => route.fulfill({ json: BOOKING }));
  await page.route("**/api/trips", (route) => {
    const body = route.request().postDataJSON() as { reservationId: string; destinationCode: string };
    expect(body).toEqual({ reservationId: BOOKING.id, destinationCode: "sao-bras" });
    return route.fulfill({ status: 201, json: TRIP });
  });
  await page.route("**/api/trips/t1", (route) =>
    route.fulfill({ json: { ...TRIP, tripReturn: state.tripReturn } }),
  );
  await page.route("**/api/trips?mine", (route) =>
    route.fulfill({ json: [{ ...TRIP, tripReturn: state.tripReturn }] }),
  );
  await page.route("**/api/charges", (route) => route.fulfill({ json: { charges: [], pendingCents: 0 } }));
  await page.route("**/api/trips/t1/return", (route) => {
    const { hubCode } = route.request().postDataJSON() as { hubCode: string };
    if (fullHub && hubCode === "praia-da-ribeira") {
      return route.fulfill({
        status: 422,
        json: {
          status: 422,
          rule: "BR12",
          detail: "O hub está cheio.",
          alternativeHubCode: "sao-bras",
          alternativeHubName: "São Brás",
          alternativeHubDistanceMeters: 650,
        },
      });
    }
    state.tripReturn = { ...TRIP_RETURN, hubCode };
    return route.fulfill({ json: state.tripReturn });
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

async function startTrip(page: Page, backend: Awaited<ReturnType<typeof fakeBackend>>) {
  await page.goto("/login");
  await expect(page.getByRole("heading", { level: 1, name: "Entrar" })).toBeVisible();
  await expectAccessible(page);
  await page.getByLabel("Código pessoal").fill("MARTA-123");
  await page.getByRole("button", { name: "Entrar" }).click();
  await expect(page.getByRole("heading", { level: 1, name: /^Olá, / })).toBeVisible();
  expect(backend.guestCode).toBe("MARTA-123");

  await page.getByLabel("Onde está?").selectOption({ label: "Hotel Alvina Mar" });
  await page.getByRole("button", { name: "Ver bicicletas" }).click();
  await expect(page).toHaveURL(new RegExp(`/hubs/${ORIGIN_HUB}/bicicletas$`));
  const list = page.getByRole("list", { name: "Bicicletas disponíveis" });
  await expect(list.getByText("B-17")).toBeVisible();
  await expect(list.getByText("Bateria 80 %")).toBeVisible();
  await expectAccessible(page);

  await page.getByRole("button", { name: "Reservar agora a B-17" }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Reservar a B-17" })).toBeVisible();
  await expect(page.getByText(/A caução de 25,00\s€ é pré-autorizada/)).toBeVisible();
  await page.getByRole("button", { name: "Confirmar reserva" }).click();

  await expect(page).toHaveURL(/\/reservas\/b1$/);
  await expect(page.getByRole("heading", { level: 1, name: "B-17 reservada" })).toBeVisible();
  await expect(page.getByText(/levante a bicicleta até \d{2}:\d{2}/)).toBeVisible();
  await expect(page.getByText(/Caução de 25,00\s€ pré-autorizada/)).toBeVisible();
  await expectAccessible(page);

  await page.getByRole("link", { name: "Desbloquear agora" }).click();
  await expect(page).toHaveURL(/\/reservas\/b1\/desbloquear$/);
  await expect(page.getByRole("heading", { level: 1, name: "Desbloquear bicicleta" })).toBeVisible();
  await page.getByLabel("Para onde vai?").selectOption({ label: "São Brás" });
  await expectAccessible(page);
  await page.getByRole("button", { name: "Desbloquear bicicleta" }).click();

  await expect(page).toHaveURL(/\/viagens\/t1$/);
  await expect(page.getByRole("heading", { level: 1, name: "Viagem em curso" })).toBeVisible();
  await expect(
    page
      .getByText("Destino", { exact: true })
      .locator("xpath=following-sibling::dd")
      .filter({ hasText: "São Brás" }),
  ).toBeVisible();
  await expectAccessible(page);
}

test.describe("@US-E1-03 @US-E6-01 @US-E6-02 @US-E8-01 @US-E8-02 @US-E9-01 @US-E9-02 jornada da Marta", () => {
  test("a Marta reserva, devolve em São Brás e encontra o encargo no histórico", async ({ page }) => {
    const backend = await fakeBackend(page);
    await startTrip(page, backend);

    await page
      .getByLabel("Em que hub vai deixar a bicicleta?")
      .selectOption({ label: "São Brás (4 docas livres)" });
    await page.getByRole("button", { name: "Devolver a bicicleta" }).click();

    await expect(page.getByRole("heading", { level: 1, name: "Viagem terminada" })).toBeVisible();
    expect(backend.tripReturn?.hubCode).toBe("sao-bras");
    const summary = page.getByRole("region", { name: "Encargo da viagem" });
    await expect(summary.getByText("Devolveu a bicicleta em São Brás ao fim de 12 min 30 s.")).toBeVisible();
    await expect(
      summary.getByText("Total", { exact: true }).locator("xpath=following-sibling::dd[1]"),
    ).toHaveText(/1,65\s€/);
    await expect(summary.getByText("Caução libertada").locator("xpath=following-sibling::dd[1]")).toHaveText(
      /23,35\s€/,
    );
    await expectAccessible(page);
    await expectTripInHistory(page, "/viagens/t1", "B-17", "1,65 €");
  });

  test("quando o hub está cheio, a Marta aceita a alternativa e conclui a devolução", async ({ page }) => {
    const backend = await fakeBackend(page, true);
    await startTrip(page, backend);
    await page.getByLabel("Em que hub vai deixar a bicicleta?").selectOption("praia-da-ribeira");
    await page.getByRole("button", { name: "Devolver a bicicleta", exact: true }).click();
    await expect(page.getByRole("alert").filter({ hasText: "O hub está cheio." })).toBeVisible();
    expect(backend.tripReturn).toBeNull();
    await page.getByRole("button", { name: /Devolver em São Brás/ }).click();
    await expect(page.getByRole("heading", { name: "Viagem terminada" })).toBeVisible();
    expect(backend.tripReturn?.hubCode).toBe("sao-bras");
  });
});

test("@US-E8-03 o Rui encerra a viagem e o encargo fica no histórico da Marta", async ({ page, context }) => {
  const backend = await fakeBackend(page);
  await startTrip(page, backend);
  const operator = await context.newPage();
  await mockStaffSession(operator, {
    id: "rui",
    email: "rui@marazul.test",
    displayName: "Rui",
    role: "COORDINATOR",
    active: true,
  });
  await operator.route("**/api/vehicles", (route) => route.fulfill({ json: [] }));
  await operator.route("**/api/trips/in-progress", (route) =>
    route.fulfill({ json: backend.tripReturn ? [] : [{ ...TRIP, elapsedSeconds: 750 }] }),
  );
  await operator.route("**/api/trips/t1/forced-close", (route) => {
    expect(route.request().method()).toBe("POST");
    backend.tripReturn = { ...TRIP_RETURN, hubCode: null };
    return route.fulfill({ json: backend.tripReturn });
  });
  await operator.goto("/painel");
  await closeTripAsOperator(operator, "B-17");
  await page.reload();
  await expect(page.getByRole("region", { name: "Encargo da viagem" })).toContainText(
    "encerrada pelo operador",
  );
  await expectTripInHistory(page, "/viagens/t1", "B-17", "1,65 €");
});
