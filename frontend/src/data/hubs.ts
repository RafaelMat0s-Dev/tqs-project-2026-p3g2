import { useEffect, useState } from "react";
import { apiFetch } from "../api/client";

export interface HubOption {
  code: string;
  name: string;
}

interface NetworkLocation extends HubOption {
  kind: "HUB" | "POINT_OF_INTEREST";
}

export const DEFAULT_HUBS: HubOption[] = [
  { code: "hotel-alvina-mar", name: "Hotel Alvina Mar" },
  { code: "praia-da-ribeira", name: "Praia da Ribeira" },
  { code: "sao-bras", name: "São Brás" },
];

export function hubName(code: string, hubs: HubOption[] = DEFAULT_HUBS): string {
  return hubs.find((hub) => hub.code === code)?.name ?? code;
}

async function fetchHubs(): Promise<HubOption[]> {
  const locations = await apiFetch<NetworkLocation[]>("/api/locations");
  return locations.filter((location) => location.kind === "HUB").map(({ code, name }) => ({ code, name }));
}

export function useHubs(): HubOption[] {
  const [hubs, setHubs] = useState(DEFAULT_HUBS);

  useEffect(() => {
    let active = true;
    fetchHubs()
      .then((real) => active && real.length > 0 && setHubs(real))
      .catch(() => active && setHubs(DEFAULT_HUBS));
    return () => {
      active = false;
    };
  }, []);

  return hubs;
}
