import { apiFetch } from "./client";

export interface AvailableVehicle {
  id: string;
  code: string;
  type: string;
  batteryPercentage: number;
}

export function searchHubVehicles(
  hubId: string,
  type?: string,
  destination?: string,
): Promise<AvailableVehicle[]> {
  void destination; // skeleton: ignored until F6
  const query = type ? `?${new URLSearchParams({ type }).toString()}` : "";
  return apiFetch<AvailableVehicle[]>(`/api/hubs/${encodeURIComponent(hubId)}/vehicles${query}`);
}
