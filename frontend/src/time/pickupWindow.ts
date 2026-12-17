import { useEffect, useState } from "react";
import { type Booking, getBookingTerms } from "../api/bookings";

const MS_PER_MINUTE = 60_000;

export type PickupPhase = "notOpen" | "open" | "closed" | "unknown";

export interface PickupEstimate {
  phase: PickupPhase;
  closesAt: number | null;
}

export function usePickupMinutes(enabled: boolean): number | null {
  const [minutes, setMinutes] = useState<number | null>(null);
  useEffect(() => {
    if (!enabled) {
      return;
    }
    let active = true;
    getBookingTerms()
      .then((terms) => active && setMinutes(terms.pickupWindowMinutes))
      .catch(() => active && setMinutes(null));
    return () => {
      active = false;
    };
  }, [enabled]);
  return minutes;
}

export function estimatePickup(booking: Booking, minutes: number | null, now: number): PickupEstimate {
  const opensAt = Date.parse(booking.startsAt);
  const closesAt = minutes === null ? null : opensAt + minutes * MS_PER_MINUTE;
  if (now < opensAt) {
    return { phase: "notOpen", closesAt };
  }
  if (closesAt === null) {
    return { phase: "unknown", closesAt };
  }
  return { phase: now <= closesAt ? "open" : "closed", closesAt };
}
