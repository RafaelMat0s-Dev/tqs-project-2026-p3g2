import { apiFetch } from "./client";

export interface ContractTerms {
  unlockFeeCents: number;
  perMinuteCents: number;
  depositCents: number;
  surchargePerMinuteCents: number;
  surchargeToleranceMinutes: number;
  surchargeCapCents: number;
  slaCriticalHours: number;
  slaNormalHours: number;
  slaPlannedHours: number;
  minimumBatteryPercentage: number;
  pickupWindowMinutes: number;
  maxDurationMinutes: number;
  minimumAge: number;
  adultAge: number;
}

export interface Contract extends ContractTerms {
  version: number;
  effectiveFrom: string;
  returnDeadline: string;
  roundTripSpeedKmh: number;
}

export const MAX_INTEGER = 2147483647;

const euros = new Intl.NumberFormat("pt-PT", { style: "currency", currency: "EUR" });

export function formatCents(cents: number): string {
  return euros.format(cents / 100);
}

export function eurosToCents(text: string): number | undefined {
  const match = /^(\d+)(?:,(\d{1,2}))?$/.exec(text.trim());
  if (match === null) {
    return undefined;
  }
  const fraction = (match[2] ?? "").padEnd(2, "0");
  const digits = `${match[1]}${fraction}`.replace(/^0+(?=\d)/, "");
  if (digits.length > String(MAX_INTEGER).length) {
    return undefined;
  }
  const cents = Number.parseInt(digits, 10);
  return cents <= MAX_INTEGER ? cents : undefined;
}

export function centsToEuros(cents: number): string {
  const digits = String(cents).padStart(3, "0");
  return `${digits.slice(0, -2)},${digits.slice(-2)}`;
}

const lisbonParts = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Europe/Lisbon",
  hourCycle: "h23",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  second: "2-digit",
});

function lisbonOffsetMs(utcMs: number): number {
  const parts = Object.fromEntries(
    lisbonParts.formatToParts(new Date(utcMs)).map((part) => [part.type, Number(part.value)]),
  );
  const asUtc = Date.UTC(parts.year, parts.month - 1, parts.day, parts.hour, parts.minute, parts.second);
  return asUtc - Math.floor(utcMs / 1000) * 1000;
}

export function lisbonLocalToUtcIso(local: string): string | undefined {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})$/.exec(local);
  if (match === null) {
    return undefined;
  }
  const [year, month, day, hour, minute] = match.slice(1).map(Number);
  const wall = Date.UTC(year, month - 1, day, hour, minute);
  const check = new Date(wall);
  if (
    check.getUTCMonth() !== month - 1 ||
    check.getUTCDate() !== day ||
    check.getUTCHours() !== hour ||
    check.getUTCMinutes() !== minute
  ) {
    return undefined;
  }
  const firstGuess = wall - lisbonOffsetMs(wall);
  return new Date(wall - lisbonOffsetMs(firstGuess)).toISOString();
}

export function getContract(): Promise<Contract> {
  return apiFetch<Contract>("/api/contract");
}

const NON_TERM_FIELDS = ["version", "effectiveFrom"];

export function publishContract(
  current: Contract,
  terms: ContractTerms,
  effectiveFrom: string,
): Promise<Contract> {
  const inherited = Object.fromEntries(
    Object.entries(current).filter(([key]) => !NON_TERM_FIELDS.includes(key)),
  );
  return apiFetch<Contract>("/api/contract", {
    method: "PUT",
    body: JSON.stringify({ ...inherited, ...terms, effectiveFrom }),
  });
}

export interface ContractChange {
  field: string;
  previousValue: string;
  newValue: string;
}

export interface ContractHistoryEntry {
  version: number;
  effectiveFrom: string;
  publishedAt: string;
  author: string | null;
  changes: ContractChange[];
  contract: Contract;
}

export interface UsageRulesUpdate {
  maxDurationMinutes: number;
  minimumAge: number;
  adultAge: number;
  returnDeadline?: string;
  roundTripSpeedKmh?: number;
}

export function getContractVersions(): Promise<ContractHistoryEntry[]> {
  return apiFetch<ContractHistoryEntry[]>("/api/contract/versions");
}

export function updateUsageRules(rules: UsageRulesUpdate): Promise<Contract> {
  return apiFetch<Contract>("/api/contract/usage-rules", {
    method: "PATCH",
    body: JSON.stringify(rules),
  });
}
