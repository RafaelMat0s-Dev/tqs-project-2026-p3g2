import { apiFetch } from "./client";

export interface Alert {
  id: string;
  vehicleCode: string;
  hubId: string;
  severity: string;
  detectedAt: string;
  acknowledgedBy: string | null;
  acknowledgedAt: string | null;
}

export function listAlerts(): Promise<Alert[]> {
  return apiFetch<Alert[]>("/api/alerts");
}

export function acknowledgeAlert(id: string): Promise<Alert> {
  return apiFetch<Alert>(`/api/alerts/${encodeURIComponent(id)}/ack`, { method: "PATCH" });
}
