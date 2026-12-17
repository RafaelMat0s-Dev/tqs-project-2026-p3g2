import { expect, test as base, type Page } from "@playwright/test";

const commonResponses = new Map<string, { status?: number; json: unknown }>([
  ["GET /actuator/health", { json: { status: "UP" } }],
  ["GET /api/auth/session", { status: 401, json: { status: 401 } }],
  ["GET /api/locations", { json: [] }],
  ["GET /api/alerts", { json: [] }],
  ["GET /api/vehicles/low-battery-threshold", { json: { minimumBatteryPercentage: 25 } }],
  ["GET /api/guests/me/stay", { json: { me: { id: "marta", adult: true }, occupants: [] } }],
  ["GET /api/bookings/mine", { json: [] }],
  ["GET /api/tickets", { json: [] }],
  ["GET /api/trips/in-progress", { json: [] }],
  ["GET /api/auth/staff", { json: [] }],
]);

const commonResponsesIgnoringQuery = new Map<string, { status?: number; json: unknown }>([
  [
    "GET /api/metrics/business",
    {
      json: {
        from: "2026-12-01",
        to: "2026-12-01",
        days: 1,
        uses: 0,
        usesPerDay: 0,
        ticketsClosed: 0,
        ticketsOnTime: 0,
        ticketsOnTimePercent: null,
      },
    },
  ],
]);

export const test = base.extend<{ mockedApi: void }>({
  mockedApi: [
    async ({ context }, use) => {
      const unexpected: string[] = [];
      await context.route(/\/(?:api|actuator|gbfs)\//, async (route) => {
        const request = route.request();
        const url = new URL(request.url());
        const key = `${request.method()} ${url.pathname}${url.search}`;
        const response =
          commonResponses.get(key) ?? commonResponsesIgnoringQuery.get(`${request.method()} ${url.pathname}`);
        if (response !== undefined) {
          await route.fulfill(response);
        } else {
          unexpected.push(key);
          await route.abort();
        }
      });
      await use();
      expect(unexpected, "Pedidos à API sem resposta simulada").toEqual([]);
    },
    { auto: true },
  ],
});

export async function mockStaffSession(page: Page, account: object) {
  await page.route("**/api/auth/session", (route) => route.fulfill({ json: account }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { token: "csrf", headerName: "X-XSRF-TOKEN" } }),
  );
}
