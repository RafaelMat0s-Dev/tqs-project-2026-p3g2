import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { createBooking, getBooking, getBookingTerms } from "./bookings";

afterEach(() => vi.unstubAllGlobals());

const BOOKING = {
  id: "r1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  status: "RESERVED",
  startsAt: "2026-11-20T09:00:00Z",
  expiresAt: "2026-11-20T09:15:00Z",
  endsAt: "2026-11-20T13:00:00Z",
  depositCents: 2500,
};

describe("bookings api", () => {
  it("getBookingTerms faz GET às condições", async () => {
    const terms = { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 };
    const fetchMock = stubApi(() => Response.json(terms));

    await expect(getBookingTerms()).resolves.toEqual(terms);
    expect(fetchMock.mock.calls[0][0]).toBe("/api/bookings/terms");
  });

  it("createBooking faz POST com o vehicleId em JSON", async () => {
    const fetchMock = stubApi(() => Response.json(BOOKING, { status: 201 }));

    await expect(createBooking("v17")).resolves.toEqual(BOOKING);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/bookings");
    expect(init.method).toBe("POST");
    expect(JSON.parse(init.body as string)).toEqual({ vehicleId: "v17" });
  });

  it("getBooking faz GET com o id codificado", async () => {
    const fetchMock = stubApi(() => Response.json(BOOKING));

    await expect(getBooking("r 1")).resolves.toEqual(BOOKING);
    expect(fetchMock.mock.calls[0][0]).toBe("/api/bookings/r%201");
  });
});
