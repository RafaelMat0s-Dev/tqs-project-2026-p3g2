export interface HubRoute {
  origin: string;
  destination: string;
  known: boolean;
  consumptionPp: number | null;
  requiredBatteryPercentage: number | null;
}

export function getRoute(hubId: string, destination: string): Promise<HubRoute> {
  return Promise.reject(new Error(`not implemented: ${hubId} ${destination}`));
}
