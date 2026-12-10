import { apiFetch } from "./client";
import type { FleetVehicle } from "./fleet";

export interface NewVehicle {
  code: string;
  type: string;
  baseHubCode: string;
}

export function registerVehicle(vehicle: NewVehicle): Promise<FleetVehicle> {
  return apiFetch<FleetVehicle>("/api/vehicles", { method: "POST", body: JSON.stringify(vehicle) });
}

function transition(id: string, action: string): Promise<FleetVehicle> {
  return apiFetch<FleetVehicle>(`/api/vehicles/${encodeURIComponent(id)}/${action}`, { method: "PATCH" });
}

export const activateVehicle = (id: string) => transition(id, "activate");
export const deactivateVehicle = (id: string) => transition(id, "deactivate");
export const retireVehicle = (id: string) => transition(id, "retire");
