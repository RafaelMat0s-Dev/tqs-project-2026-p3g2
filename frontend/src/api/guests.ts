import { apiFetch } from "./client";

export interface StayOccupant {
  id: string;
  name: string;
  minor: boolean;
  canBeAuthorized: boolean;
  tooYoung: boolean;
  authorized: boolean;
}

export interface MyStay {
  me: { id: string; adult: boolean };
  occupants: StayOccupant[];
}

export function fetchMyStay(): Promise<MyStay> {
  return apiFetch<MyStay>("/api/guests/me/stay");
}

export function authorizeMinor(minorId: string): Promise<StayOccupant> {
  return apiFetch<StayOccupant>(`/api/guests/${encodeURIComponent(minorId)}/authorization`, {
    method: "POST",
  });
}

export async function revokeMinor(minorId: string): Promise<void> {
  await apiFetch<undefined>(`/api/guests/${encodeURIComponent(minorId)}/authorization`, {
    method: "DELETE",
  });
}
