export interface HubOption {
  code: string;
  name: string;
}

export const HUBS: HubOption[] = [
  { code: "hotel-alvina-mar", name: "Hotel Alvina Mar" },
  { code: "praia-da-ribeira", name: "Praia da Ribeira" },
  { code: "sao-bras", name: "São Brás" },
];

export function hubName(code: string): string {
  return HUBS.find((hub) => hub.code === code)?.name ?? code;
}
