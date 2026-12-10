import { apiFetch } from "./client";

export interface ReturnWarning {
  issuedAt: string;
  batteryPercentage: number;
}

export interface Trip {
  id: string;
  reservationId: string;
  vehicleId: string;
  vehicleCode: string;
  startedAt: string;
  originHubCode: string;
  destinationCode: string | null;
  returnRequiredPercentage: number | null;
  returnWarning: ReturnWarning | null;
}

const TRIPS_PATH = "/api/trips";

export function unlockReservation(reservationId: string, destinationCode: string): Promise<Trip> {
  return apiFetch<Trip>(TRIPS_PATH, {
    method: "POST",
    body: JSON.stringify({ reservationId, destinationCode }),
  });
}

export function getTrip(id: string): Promise<Trip> {
  return apiFetch<Trip>(`${TRIPS_PATH}/${encodeURIComponent(id)}`);
}
