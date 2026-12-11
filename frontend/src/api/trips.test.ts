import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { getTrip, listMyTrips, returnTrip, unlockReservation } from "./trips";

afterEach(() => vi.unstubAllGlobals());

const TRIP = {
  id: "t1",
  reservationId: "r1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  startedAt: "2026-12-01T15:17:00Z",
  originHubCode: "sao-bras",
  destinationCode: "miradouro",
  returnRequiredPercentage: 24.3,
  returnWarning: null,
};

describe("trips api", () => {
  it("unlockReservation envia a reserva e o destino, sem o hóspede", async () => {
    const fetchMock = stubApi(() => Response.json(TRIP, { status: 201 }));

    await expect(unlockReservation("r1", "miradouro")).resolves.toEqual(TRIP);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/trips");
    expect(init.method).toBe("POST");
    expect(JSON.parse(init.body as string)).toEqual({ reservationId: "r1", destinationCode: "miradouro" });
  });

  it("getTrip faz GET à viagem com o identificador codificado", async () => {
    const fetchMock = stubApi(() => Response.json(TRIP));

    await expect(getTrip("t 1")).resolves.toEqual(TRIP);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/trips/t%201");
    expect(init.method).toBeUndefined();
  });

  it("returnTrip envia só o hub para a devolução da viagem", async () => {
    const fetchMock = stubApi(() => Response.json({ tripId: "t1", chargeCents: 250 }));

    await expect(returnTrip("t 1", "hotel-alvina-mar")).resolves.toEqual({ tripId: "t1", chargeCents: 250 });

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/trips/t%201/return");
    expect(init.method).toBe("POST");
    expect(JSON.parse(init.body as string)).toEqual({ hubCode: "hotel-alvina-mar" });
  });

  it("listMyTrips pede o histórico do próprio hóspede", async () => {
    const fetchMock = stubApi(() => Response.json([TRIP]));

    await expect(listMyTrips()).resolves.toEqual([TRIP]);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/trips?mine");
    expect(init.method).toBeUndefined();
  });
});
