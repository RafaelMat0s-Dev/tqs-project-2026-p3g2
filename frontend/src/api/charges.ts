import { apiFetch } from "./client";
import type { SettlementStatus } from "./trips";

export interface TripCharge {
  tripId: string;
  createdAt: string;
  settledAt: string | null;
  chargeCents: number;
  depositCents: number;
  capturedCents: number;
  releasedCents: number;
  extraCents: number;
  status: SettlementStatus;
  pendingCents: number;
  attempts: number;
  retrying: boolean;
}

export interface GuestCharges {
  charges: TripCharge[];
  pendingCents: number;
}

export function listMyCharges(): Promise<GuestCharges> {
  return apiFetch<GuestCharges>("/api/charges");
}
