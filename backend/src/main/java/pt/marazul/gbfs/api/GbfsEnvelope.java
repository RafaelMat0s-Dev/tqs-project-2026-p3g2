package pt.marazul.gbfs.api;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record GbfsEnvelope<T>(Instant lastUpdated, int ttl, String version, T data) {
    private static final String GBFS_VERSION = "3.0";
    private static final int ALWAYS_REFRESH = 0;

    static <T> GbfsEnvelope<T> of(Instant lastUpdated, T data) {
        return new GbfsEnvelope<>(lastUpdated, ALWAYS_REFRESH, GBFS_VERSION, data);
    }
}
