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
  const params = new URLSearchParams();
  if (type) {
    params.set("type", type);
  }
  if (destination) {
    params.set("destino", destination);
  }
  const query = params.size > 0 ? `?${params.toString()}` : "";
  return apiFetch<AvailableVehicle[]>(`/api/hubs/${encodeURIComponent(hubId)}/vehicles${query}`);
}

const TYPE_LABELS: Record<string, string> = {
  E_BIKE: "Elétrica",
  CARGO: "De carga",
};

export function typeLabel(type: string): string {
  return TYPE_LABELS[type] ?? type;
}
