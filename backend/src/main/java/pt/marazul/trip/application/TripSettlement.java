package pt.marazul.trip.application;

public record TripSettlement(long depositCents, long capturedCents, long releasedCents, long extraCents, Status status,
                             boolean retrying) {
    public enum Status { SETTLING, CAPTURED, CHARGED, PENDING, FAILED }
}
