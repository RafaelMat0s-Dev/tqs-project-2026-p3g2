import { apiFetch } from "./client";

export interface HubRoute {
  origin: string;
  destination: string;
  known: boolean;
  consumptionPp: number | null;
  requiredBatteryPercentage: number | null;
}

export function getRoute(hubId: string, destination: string): Promise<HubRoute> {
  return apiFetch<HubRoute>(
    `/api/hubs/${encodeURIComponent(hubId)}/percurso?destino=${encodeURIComponent(destination)}`,
  );
}
