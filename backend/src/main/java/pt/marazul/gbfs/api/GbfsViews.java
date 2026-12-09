package pt.marazul.gbfs.api;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.List;

public final class GbfsViews {
    private GbfsViews() {
    }

    public record Discovery(List<Feed> feeds) {
    }

    public record Feed(String name, String url) {
    }

    public record Text(String text, String language) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record SystemInformation(String systemId, List<String> languages, List<Text> name, String openingHours,
                                    String feedContactEmail, String timezone) {
    }

    public record StationList<T>(List<T> stations) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record StationInformation(String stationId, List<Text> name, double lat, double lon, int capacity) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record StationStatus(String stationId, int numVehiclesAvailable, int numDocksAvailable,
                                boolean isInstalled, boolean isRenting, boolean isReturning, Instant lastReported) {
    }
}
