export interface Booking {
  id: string;
  vehicleId: string;
  vehicleCode: string;
  status: string;
  startsAt: string;
  expiresAt: string;
  endsAt: string;
  depositCents: number;
}

export interface BookingTerms {
  depositCents: number;
  pickupWindowMinutes: number;
  maxDurationMinutes: number;
}

export function getBookingTerms(): Promise<BookingTerms> {
  throw new Error("SCRUM-28 Task 7");
}

export function createBooking(vehicleId: string): Promise<Booking> {
  void vehicleId;
  throw new Error("SCRUM-28 Task 7");
}

export function getBooking(id: string): Promise<Booking> {
  void id;
  throw new Error("SCRUM-28 Task 7");
}
