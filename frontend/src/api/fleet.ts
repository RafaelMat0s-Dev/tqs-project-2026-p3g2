import { apiFetch } from "./client";

export type VehicleStatus = "DISABLED" | "AVAILABLE" | "RESERVED" | "IN_USE" | "MAINTENANCE" | "RETIRED";

export interface FleetVehicle {
  id: string;
  code: string;
  type: string;
  baseHubCode: string;
  status: VehicleStatus;
  batteryPercentage: number | null;
  lastReadingAt: string | null;
}

export const STATUS_LABELS: Record<VehicleStatus, string> = {
  AVAILABLE: "Disponíveis",
  RESERVED: "Reservadas",
  IN_USE: "Em uso",
  MAINTENANCE: "Em manutenção",
  DISABLED: "Inativas",
  RETIRED: "Abatidas",
};

export function listFleet(): Promise<FleetVehicle[]> {
  return apiFetch<FleetVehicle[]>("/api/vehicles");
}
