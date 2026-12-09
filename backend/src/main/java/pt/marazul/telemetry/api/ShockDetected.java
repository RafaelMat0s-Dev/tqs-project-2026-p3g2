package pt.marazul.telemetry.api;

import java.time.Instant;
import java.util.UUID;

public record ShockDetected(UUID alertId, String vehicleCode, String hubId, Instant detectedAt) { }
