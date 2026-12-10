package pt.marazul.trip.application;

public record TripSettlement(long depositCents, long capturedCents, long releasedCents, long extraCents, Status status) {
    public enum Status { CAPTURED, CHARGED, PENDING }
}
