import { apiFetch } from "./client";

export interface ReturnWarning {
  issuedAt: string;
  batteryPercentage: number;
}

export interface TripReturn {
  tripId: string;
  /** null quando o coordenador fez o fecho forçado da viagem (US-E8-03). */
  hubCode: string | null;
  startedAt: string;
  endedAt: string;
  durationSeconds: number;
  contractVersion: number;
  chargedMinutes: number;
  unlockFeeCents: number;
  timeCents: number;
  surchargeMinutes: number;
  surchargeCents: number;
  chargeCents: number;
  settlement?: TripSettlement | null;
}

export type SettlementStatus = "SETTLING" | "CAPTURED" | "CHARGED" | "PENDING" | "FAILED";
export type TripHistoryStatus = "IN_PROGRESS" | "FINISHED";

export interface TripSettlement {
  depositCents: number;
  capturedCents: number;
  releasedCents: number;
  extraCents: number;
  status: SettlementStatus;
  retrying: boolean;
  pendingCents?: number;
}

export interface ReturnRefusal {
  rule?: string;
  alternativeHubCode?: string;
  alternativeHubName?: string;
  alternativeHubDistanceMeters?: number;
  operatorContact?: string;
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
  tripReturn?: TripReturn | null;
  status?: TripHistoryStatus;
  durationSeconds?: number;
  chargedMinutes?: number;
  unlockFeeCents?: number;
  timeCents?: number;
  surchargeMinutes?: number;
  surchargeCents?: number;
  chargeCents?: number;
  pendingCents?: number;
}

const TRIPS_PATH = "/api/trips";

export function listMyTrips(): Promise<Trip[]> {
  return apiFetch<Trip[]>(`${TRIPS_PATH}?mine`);
}

export function unlockReservation(reservationId: string, destinationCode: string): Promise<Trip> {
  return apiFetch<Trip>(TRIPS_PATH, {
    method: "POST",
    body: JSON.stringify({ reservationId, destinationCode }),
  });
}

export function getTrip(id: string): Promise<Trip> {
  return apiFetch<Trip>(`${TRIPS_PATH}/${encodeURIComponent(id)}`);
}

export interface TripInProgress {
  id: string;
  vehicleCode: string;
  originHubCode: string;
  destinationCode: string | null;
  startedAt: string;
  elapsedSeconds: number;
}

export function listTripsInProgress(): Promise<TripInProgress[]> {
  return apiFetch<TripInProgress[]>(`${TRIPS_PATH}/in-progress`);
}

export function forceCloseTrip(id: string): Promise<TripReturn> {
  return apiFetch<TripReturn>(`${TRIPS_PATH}/${encodeURIComponent(id)}/forced-close`, { method: "POST" });
}

export function returnTrip(id: string, hubCode: string): Promise<TripReturn> {
  return apiFetch<TripReturn>(`${TRIPS_PATH}/${encodeURIComponent(id)}/return`, {
    method: "POST",
    body: JSON.stringify({ hubCode }),
  });
}
