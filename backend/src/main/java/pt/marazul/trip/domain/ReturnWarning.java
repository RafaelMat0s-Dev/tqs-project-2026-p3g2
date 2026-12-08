package pt.marazul.trip.domain;

import java.time.Instant;

public record ReturnWarning(Instant issuedAt, int batteryPercentage) { }
