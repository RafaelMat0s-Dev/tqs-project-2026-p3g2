import { ApiError, apiFetch } from "./client";

export const SIMULATED_CARD_TOKEN = "tok_visa";

export type BookingStatus = "RESERVED" | "CONVERTED" | "EXPIRED" | "CANCELLED" | "COMPLETED";

export interface Booking {
  id: string;
  vehicleId: string;
  vehicleCode: string;
  hubId: string;
  status: BookingStatus;
  startsAt: string;
  expiresAt: string;
  endsAt: string;
  depositCents: number;
  cancelledAt: string | null;
}

export interface BookingTerms {
  depositCents: number;
  pickupWindowMinutes: number;
  maxDurationMinutes: number;
}

const BOOKINGS_PATH = "/api/bookings";
const BOOKING_FAILED = "Não foi possível reservar. Tente novamente dentro de momentos.";
const CANCEL_FAILED = "Não foi possível cancelar a reserva. Tente novamente dentro de momentos.";

export function getBookingTerms(): Promise<BookingTerms> {
  return apiFetch<BookingTerms>(`${BOOKINGS_PATH}/terms`);
}

export function createBooking(vehicleId: string): Promise<Booking> {
  return apiFetch<Booking>(BOOKINGS_PATH, { method: "POST", body: JSON.stringify({ vehicleId }) });
}

export function getBooking(id: string): Promise<Booking> {
  return apiFetch<Booking>(`${BOOKINGS_PATH}/${encodeURIComponent(id)}`);
}

export function scheduleBooking(vehicleId: string, startsAt: string): Promise<Booking> {
  return apiFetch<Booking>(BOOKINGS_PATH, {
    method: "POST",
    body: JSON.stringify({ vehicleId, startsAt, paymentMethod: SIMULATED_CARD_TOKEN }),
  });
}

export function listMyBookings(): Promise<Booking[]> {
  return apiFetch<Booking[]>(`${BOOKINGS_PATH}/mine`);
}

export function cancelBooking(id: string): Promise<Booking> {
  return apiFetch<Booking>(`${BOOKINGS_PATH}/${encodeURIComponent(id)}`, { method: "DELETE" });
}

const RULE_MESSAGES: Record<string, string> = {
  BR7: "Esta bicicleta já está reservada nesse período. Escolha outra hora ou outra bicicleta.",
  BR8: "Já tem uma reserva ativa. Cancele-a antes de fazer outra.",
  BR9: "A pré-autorização da caução foi recusada.",
  BR1: "Esta bicicleta deixou de estar disponível para reserva.",
};

const SERVER_DETAIL_RULES = new Set(["BR13", "BR14"]);

export function bookingErrorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) {
    return BOOKING_FAILED;
  }
  if (error.status === 400) {
    return "Escolha um dia e uma hora no futuro.";
  }
  if (error.rule !== undefined && SERVER_DETAIL_RULES.has(error.rule)) {
    return error.problem.detail ?? BOOKING_FAILED;
  }
  return (error.rule !== undefined && RULE_MESSAGES[error.rule]) || BOOKING_FAILED;
}

export function cancelErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 403) {
      return "Esta reserva pertence a outro hóspede.";
    }
    if (error.status === 404) {
      return "Não encontrámos esta reserva.";
    }
    if (error.status === 409 && error.rule === "RESERVATION_LIFECYCLE") {
      return "Esta reserva já não pode ser cancelada: a viagem já começou ou o prazo terminou.";
    }
  }
  return CANCEL_FAILED;
}
