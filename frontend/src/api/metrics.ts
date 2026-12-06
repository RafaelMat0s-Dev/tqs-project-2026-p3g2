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
