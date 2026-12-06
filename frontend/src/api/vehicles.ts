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
  // eslint-disable-next-line @typescript-eslint/no-unused-vars -- skeleton: implemented in F6
  destination?: string,
): Promise<AvailableVehicle[]> {
  const query = type ? `?${new URLSearchParams({ type }).toString()}` : "";
  return apiFetch<AvailableVehicle[]>(`/api/hubs/${encodeURIComponent(hubId)}/vehicles${query}`);
}
