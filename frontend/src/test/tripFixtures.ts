import type { Location } from "../api/locations";
import type { Trip, TripReturn } from "../api/trips";
import { CSRF_URL } from "./mockApi";
import { MARTA_BOOKING } from "./bookingFixtures";
import { vi } from "vitest";

export const SAO_BRAS: Location = {
  code: "sao-bras",
  name: "São Brás",
  kind: "HUB",
  latitude: 40.64,
  longitude: -8.65,
  docks: 10,
  freeDocks: 4,
  acceptsReturns: true,
};

export const ALVINA: Location = {
  ...SAO_BRAS,
  code: "hotel-alvina-mar",
  name: "Hotel Alvina Mar",
  freeDocks: 6,
};

export const MIRADOURO: Location = {
  code: "miradouro",
  name: "Miradouro",
  kind: "POINT_OF_INTEREST",
  latitude: 40.65,
  longitude: -8.66,
  docks: 0,
  freeDocks: 0,
  acceptsReturns: false,
};

export const LOCATIONS: Location[] = [ALVINA, SAO_BRAS, MIRADOURO];

export const TRIP_TO_MIRADOURO: Trip = {
  id: "t1",
  reservationId: MARTA_BOOKING.id,
  vehicleId: "v17",
  vehicleCode: "B-17",
  startedAt: "2026-12-01T15:17:00Z",
  originHubCode: ALVINA.code,
  destinationCode: MIRADOURO.code,
  returnRequiredPercentage: 24.3,
  returnWarning: null,
};

export const TRIP_WITH_WARNING: Trip = {
  ...TRIP_TO_MIRADOURO,
  returnWarning: { issuedAt: "2026-12-01T15:25:00Z", batteryPercentage: 24 },
};

export const TRIP_TO_HUB: Trip = {
  ...TRIP_TO_MIRADOURO,
  destinationCode: SAO_BRAS.code,
  returnRequiredPercentage: null,
};

export const PRAIA: Location = {
  ...SAO_BRAS,
  code: "praia-da-ribeira",
  name: "Praia da Ribeira",
  freeDocks: 0,
};

export const RETURN_LOCATIONS: Location[] = [ALVINA, PRAIA, SAO_BRAS, MIRADOURO];

export const RETURN_AT_ALVINA: TripReturn = {
  tripId: "t1",
  hubCode: ALVINA.code,
  startedAt: "2026-12-01T15:17:00Z",
  endedAt: "2026-12-01T15:47:00Z",
  durationSeconds: 1800,
  contractVersion: 1,
  chargedMinutes: 30,
  unlockFeeCents: 100,
  timeCents: 150,
  surchargeMinutes: 0,
  surchargeCents: 0,
  chargeCents: 250,
  settlement: {
    depositCents: 2500,
    capturedCents: 250,
    releasedCents: 2250,
    extraCents: 0,
    status: "CAPTURED",
    retrying: false,
  },
};

export const RETURN_AFTER_TEN_HOURS: TripReturn = {
  ...RETURN_AT_ALVINA,
  endedAt: "2026-12-02T01:17:00Z",
  durationSeconds: 36000,
  chargedMinutes: 600,
  timeCents: 3000,
  surchargeMinutes: 355,
  surchargeCents: 2500,
  chargeCents: 5600,
  settlement: {
    depositCents: 2500,
    capturedCents: 2500,
    releasedCents: 0,
    extraCents: 3100,
    status: "CHARGED",
    retrying: false,
  },
};

type Reply = () => Response | Promise<Response>;

export function stubRoutes(routes: Record<string, Reply[]>) {
  const counters = new Map<string, number>();
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    if (url === CSRF_URL) {
      return Response.json({ headerName: "X-XSRF-TOKEN", token: "tok" });
    }
    const key = `${init?.method ?? "GET"} ${url}`;
    const replies = routes[key];
    if (replies === undefined) {
      return new Response("{}", { status: 404 });
    }
    const index = counters.get(key) ?? 0;
    counters.set(key, index + 1);
    return replies[Math.min(index, replies.length - 1)]();
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

export function json(body: unknown, status = 200): Reply {
  return () => Response.json(body, { status });
}

export function problemReply(status: number, body: object = {}): Reply {
  return () =>
    new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/problem+json" } });
}
