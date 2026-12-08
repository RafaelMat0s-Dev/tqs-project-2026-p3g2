import type { Booking } from "../api/bookings";
import { saveSession } from "../auth/session";

export const HUB = "hotel-alvina-mar";

export const MARTA_BOOKING: Booking = {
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

export const OPEN_WINDOW_BOOKING: Booking = {
  ...MARTA_BOOKING,
  id: "b2",
  vehicleCode: "B-30",
  startsAt: "2000-01-01T10:00:00Z",
  expiresAt: "2999-01-01T00:00:00Z",
  endsAt: "2999-01-01T04:00:00Z",
};

export const RUNNING_BOOKING: Booking = {
  ...OPEN_WINDOW_BOOKING,
  id: "b3",
  vehicleCode: "B-21",
  status: "CONVERTED",
};

export function signInAsMarta(): void {
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
}
