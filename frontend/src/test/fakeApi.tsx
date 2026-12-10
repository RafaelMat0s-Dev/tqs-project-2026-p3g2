import { render } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { vi } from "vitest";
import type { StaffAccount } from "../api/staff";
import { App } from "../App";

type Handler = (init: RequestInit) => Response | Promise<Response>;

export const SOFIA: StaffAccount = {
  id: "s1",
  email: "sofia@marazul.test",
  displayName: "Sofia Andrade",
  role: "ADMINISTRATOR",
  active: true,
};
export const RUI: StaffAccount = {
  id: "r1",
  email: "rui@marazul.test",
  displayName: "Rui Sampaio",
  role: "COORDINATOR",
  active: true,
};
export const NIDIA: StaffAccount = {
  id: "n1",
  email: "nidia@marazul.test",
  displayName: "Nídia Tavares",
  role: "TECHNICIAN",
  active: true,
};
export const HELENA: StaffAccount = {
  id: "h1",
  email: "helena@marazul.test",
  displayName: "Helena Costa",
  role: "CLIENT_MANAGER",
  active: true,
};

export const CONTRACT_V1 = {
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

export function problem(status: number, detail?: string): Response {
  return new Response(JSON.stringify({ status, detail }), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

export function fakeApi(routes: Record<string, Handler>, session: StaffAccount | null = null) {
  const defaults: Record<string, Handler> = {
    "GET /api/auth/csrf": () => Response.json({ headerName: "X-XSRF-TOKEN", token: "csrf-token" }),
    "GET /api/auth/session": () => (session ? Response.json(session) : problem(401)),
    "GET /actuator/health": () => Response.json({ status: "UP" }),
  };
  const all = { ...defaults, ...routes };
  const fetchMock = vi.fn().mockImplementation(async (url: string, init: RequestInit = {}) => {
    const key = `${(init.method ?? "GET").toUpperCase()} ${url}`;
    const handler = all[key];
    return handler ? handler(init) : problem(404, `sem resposta simulada para ${key}`);
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

export function callTo(fetchMock: ReturnType<typeof fakeApi>, method: string, url: string) {
  const call = fetchMock.mock.calls.find(
    ([calledUrl, init]) =>
      calledUrl === url && ((init as RequestInit | undefined)?.method ?? "GET") === method,
  );
  return call?.[1] as RequestInit | undefined;
}

export function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  );
}
