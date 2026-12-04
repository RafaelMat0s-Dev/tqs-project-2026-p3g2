import { apiFetch } from "./client";

export interface Contract {
  version: number;
  effectiveFrom: string;
  unlockFeeCents: number;
  perMinuteCents: number;
  depositCents: number;
  surchargePerMinuteCents: number;
  surchargeToleranceMinutes: number;
  surchargeCapCents: number;
  slaCriticalHours: number;
  slaHighHours: number;
  slaNormalHours: number;
  minimumBatteryPercentage: number;
  pickupWindowMinutes: number;
  maxDurationMinutes: number;
}

const euros = new Intl.NumberFormat("pt-PT", { style: "currency", currency: "EUR" });

export function formatCents(cents: number): string {
  return euros.format(cents / 100);
}

export function getContract(): Promise<Contract> {
  return apiFetch<Contract>("/api/contract");
}
