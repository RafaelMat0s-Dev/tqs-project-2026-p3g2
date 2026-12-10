import { apiFetch } from "./client";

export interface TechnicalMetrics {
  requests: number;
  latencyP95Millis: number | null;
  serverErrorPercent: number | null;
  telemetryDelayP95Seconds: number | null;
  serverErrorsAboveLimit: boolean;
  telemetryDelayAboveLimit: boolean;
}

export function getTechnicalMetrics(): Promise<TechnicalMetrics> {
  return apiFetch<TechnicalMetrics>("/api/metrics/technical");
}

export interface BusinessMetrics {
  from: string;
  to: string;
  days: number;
  uses: number;
  usesPerDay: number;
  ticketsClosed: number;
  ticketsOnTime: number;
  ticketsOnTimePercent: number | null;
}

export function getBusinessMetrics(from: string, to: string): Promise<BusinessMetrics> {
  const params = new URLSearchParams({ from, to });
  return apiFetch<BusinessMetrics>(`/api/metrics/business?${params.toString()}`);
}
