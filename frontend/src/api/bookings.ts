import { apiFetch } from "./client";

export interface Booking {
  id: string;
  vehicleId: string;
  vehicleCode: string;
  status: string;
  startsAt: string;
  expiresAt: string;
  endsAt: string;
  depositCents: number;
}

export interface BookingTerms {
  depositCents: number;
  pickupWindowMinutes: number;
  maxDurationMinutes: number;
}

export function getBookingTerms(): Promise<BookingTerms> {
  return apiFetch<BookingTerms>("/api/bookings/terms");
}

export function createBooking(vehicleId: string): Promise<Booking> {
  return apiFetch<Booking>("/api/bookings", { method: "POST", body: JSON.stringify({ vehicleId }) });
}

export function getBooking(id: string): Promise<Booking> {
  return apiFetch<Booking>(`/api/bookings/${encodeURIComponent(id)}`);
}
