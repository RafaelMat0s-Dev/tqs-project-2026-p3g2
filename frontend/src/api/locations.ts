import { apiFetch } from "./client";

export type LocationKind = "HUB" | "POINT_OF_INTEREST";

export interface Location {
  code: string;
  name: string;
  kind: LocationKind;
  latitude: number;
  longitude: number;
  docks: number;
  freeDocks: number;
  acceptsReturns: boolean;
}

export function listLocations(): Promise<Location[]> {
  return apiFetch<Location[]>("/api/locations");
}
