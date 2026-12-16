import { useEffect, useState } from "react";
import type { Booking } from "../api/bookings";
import { listMyTrips, type Trip } from "../api/trips";

export function useReservationTrip(booking: Booking): Trip | null {
  const [trip, setTrip] = useState<Trip | null>(null);
  const converted = booking.status === "CONVERTED" || booking.status === "COMPLETED";
  const reservationId = booking.id;
  useEffect(() => {
    if (!converted) {
      return;
    }
    let active = true;
    listMyTrips()
      .then(
        (trips) =>
          active && setTrip(trips.find((candidate) => candidate.reservationId === reservationId) ?? null),
      )
      .catch(() => active && setTrip(null));
    return () => {
      active = false;
    };
  }, [converted, reservationId]);
  return trip;
}
