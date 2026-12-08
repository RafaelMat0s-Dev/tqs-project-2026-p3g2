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

export const STATUS_ORDER: VehicleStatus[] = [
  "AVAILABLE",
  "RESERVED",
  "IN_USE",
  "MAINTENANCE",
  "DISABLED",
  "RETIRED",
];

export const STATUS_NAMES: Record<VehicleStatus, string> = {
  AVAILABLE: "Disponível",
  RESERVED: "Reservada",
  IN_USE: "Em uso",
  MAINTENANCE: "Em manutenção",
  DISABLED: "Inativa",
  RETIRED: "Abatida",
};

interface LowBatteryThreshold {
  minimumBatteryPercentage: number;
}

export function getLowBatteryThreshold(): Promise<number> {
  return apiFetch<LowBatteryThreshold>("/api/vehicles/low-battery-threshold").then(
    (threshold) => threshold.minimumBatteryPercentage,
  );
}

export function isLowBattery(vehicle: Pick<FleetVehicle, "batteryPercentage">, minimum: number): boolean {
  return vehicle.batteryPercentage !== null && vehicle.batteryPercentage < minimum;
}
