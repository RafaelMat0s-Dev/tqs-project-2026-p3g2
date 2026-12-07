import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { ApiError } from "./client";
import { clearSession, saveSession } from "../auth/session";
import {
  type Booking,
  bookingErrorMessage,
  cancelBooking,
  cancelErrorMessage,
  createBooking,
  getBooking,
  getBookingTerms,
  listMyBookings,
  scheduleBooking,
  SIMULATED_CARD_TOKEN,
} from "./bookings";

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
  hubId: "hotel-alvina-mar",
  cancelledAt: null,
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

const SCHEDULED_BOOKING: Booking = {
  id: "b1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  hubId: "hotel-alvina-mar",
  status: "RESERVED",
  startsAt: "2026-12-05T10:00:00Z",
  expiresAt: "2026-12-05T10:15:00Z",
  endsAt: "2026-12-05T14:00:00Z",
  depositCents: 2500,
  cancelledAt: null,
};

function answering(handler: (url: string, init: RequestInit) => Response) {
  const fetchMock = vi
    .fn()
    .mockImplementation(async (url: string, init: RequestInit = {}) =>
      url === "/api/auth/csrf"
        ? Response.json({ headerName: "X-XSRF-TOKEN", token: "c" })
        : handler(url, init),
    );
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

function problemResponse(status: number, body: Record<string, unknown> = {}) {
  return new Response(JSON.stringify({ status, ...body }), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

function failure(status: number, rule?: string, detail?: string) {
  return new ApiError(status, { status, rule, detail });
}

describe("bookings API: período e cancelamento", () => {
  beforeEach(() => {
    saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
  });
  afterEach(clearSession);

  it("o cartão de demonstração é tok_visa", () => {
    expect(SIMULATED_CARD_TOKEN).toBe("tok_visa");
  });

  it("scheduleBooking envia o veículo, o início e o pagamento e devolve a reserva", async () => {
    const fetchMock = answering(() => Response.json(SCHEDULED_BOOKING, { status: 201 }));

    const booking = await scheduleBooking("v17", "2026-12-05T10:00:00.000Z");

    expect(booking).toEqual(SCHEDULED_BOOKING);
    const [url, init] = fetchMock.mock.calls.find(([called]) => called === "/api/bookings") as [
      string,
      RequestInit,
    ];
    expect(url).toBe("/api/bookings");
    expect(init.method).toBe("POST");
    expect(JSON.parse(init.body as string)).toEqual({
      vehicleId: "v17",
      startsAt: "2026-12-05T10:00:00.000Z",
      paymentMethod: "tok_visa",
    });
    expect(new Headers(init.headers).get("Authorization")).toBe("Bearer t1");
  });

  it("listMyBookings pede as reservas do hóspede", async () => {
    const fetchMock = answering(() => Response.json([SCHEDULED_BOOKING]));

    expect(await listMyBookings()).toEqual([SCHEDULED_BOOKING]);
    expect(fetchMock).toHaveBeenCalledWith("/api/bookings/mine", expect.anything());
  });

  it("cancelBooking usa DELETE e devolve a reserva cancelada", async () => {
    const cancelled = { ...SCHEDULED_BOOKING, status: "CANCELLED", cancelledAt: "2026-12-04T09:00:00Z" };
    const fetchMock = answering(() => Response.json(cancelled));

    expect(await cancelBooking("b1")).toEqual(cancelled);
    const [, init] = fetchMock.mock.calls.find(([called]) => called === "/api/bookings/b1") as [
      string,
      RequestInit,
    ];
    expect(init.method).toBe("DELETE");
  });

  it("propaga o Problem Details como ApiError", async () => {
    answering(() => problemResponse(409, { rule: "BR7" }));

    await expect(scheduleBooking("v17", "2026-12-05T10:00:00.000Z")).rejects.toMatchObject({
      status: 409,
      rule: "BR7",
    });
  });
});

describe("bookingErrorMessage", () => {
  it.each([
    [
      failure(409, "BR7"),
      "Esta bicicleta já está reservada nesse período. Escolha outra hora ou outra bicicleta.",
    ],
    [failure(422, "BR8"), "Já tem uma reserva ativa. Cancele-a antes de fazer outra."],
    [failure(422, "BR9"), "A pré-autorização da caução foi recusada."],
    [failure(422, "BR1"), "Esta bicicleta deixou de estar disponível para reserva."],
    [failure(422, "BR13", "O código já não é válido."), "O código já não é válido."],
    [failure(422, "BR14", "Fora da estadia."), "Fora da estadia."],
    [failure(400), "Escolha um dia e uma hora no futuro."],
    [failure(500), "Não foi possível reservar. Tente novamente dentro de momentos."],
    [failure(422, "BR99"), "Não foi possível reservar. Tente novamente dentro de momentos."],
    [new Error("rede"), "Não foi possível reservar. Tente novamente dentro de momentos."],
  ])("traduz %o", (error, message) => {
    expect(bookingErrorMessage(error)).toBe(message);
  });

  it.each([["BR13"], ["BR14"]])("%s sem detail usa a mensagem genérica", (rule) => {
    expect(bookingErrorMessage(failure(422, rule))).toBe(
      "Não foi possível reservar. Tente novamente dentro de momentos.",
    );
  });
});

describe("cancelErrorMessage", () => {
  it.each([
    [failure(403), "Esta reserva pertence a outro hóspede."],
    [failure(404), "Não encontrámos esta reserva."],
    [
      failure(409, "RESERVATION_LIFECYCLE"),
      "Esta reserva já não pode ser cancelada: a viagem já começou ou o prazo terminou.",
    ],
    [failure(500), "Não foi possível cancelar a reserva. Tente novamente dentro de momentos."],
    [new Error("rede"), "Não foi possível cancelar a reserva. Tente novamente dentro de momentos."],
  ])("traduz %o", (error, message) => {
    expect(cancelErrorMessage(error)).toBe(message);
  });
});
