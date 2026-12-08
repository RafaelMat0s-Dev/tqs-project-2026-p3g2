package pt.marazul.metrics.domain;

import java.util.OptionalLong;

public record TechnicalSummary(long requests, OptionalLong latencyP95Millis, OptionalLong serverErrorTenthsPercent,
                               OptionalLong telemetryDelayP95Millis, boolean serverErrorsAboveLimit,
                               boolean telemetryDelayAboveLimit) {
}
