package pt.marazul.network.domain;

import java.util.regex.Pattern;

import pt.marazul.shared.domain.BusinessRuleViolation;

public record Location(String code, String name, LocationKind kind, double latitude, double longitude, Integer docks) {
    public static final String RULE = "LOCATION";
    public static final int MIN_DOCKS = 4;
    public static final int MAX_DOCKS = 40;

    private static final Pattern CODE_PATTERN = Pattern.compile("[a-z0-9]++(?:-[a-z0-9]++)*+");
    private static final int MAX_CODE_LENGTH = 64;
    private static final int MAX_NAME_LENGTH = 120;
    private static final double EARTH_RADIUS_METERS = 6_371_000;

    public Location {
        require(code != null && code.length() <= MAX_CODE_LENGTH && CODE_PATTERN.matcher(code).matches(),
                "O código do local só pode ter letras minúsculas, algarismos e hífenes, até 64 caracteres.");
        require(name != null && !name.isBlank() && name.length() <= MAX_NAME_LENGTH,
                "O nome do local é obrigatório e tem no máximo 120 caracteres.");
        require(kind != null, "O local tem de ser um hub ou um ponto de interesse.");
        require(latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180,
                "As coordenadas têm de ter latitude entre -90 e 90 e longitude entre -180 e 180.");
        if (kind == LocationKind.HUB) {
            if (docks == null || docks < MIN_DOCKS || docks > MAX_DOCKS) {
                throw new BusinessRuleViolation("BR12",
                        "Um hub tem de ter entre " + MIN_DOCKS + " e " + MAX_DOCKS + " docas.");
            }
        } else {
            require(docks == null, "Um ponto de interesse não tem docas, porque não aceita devoluções.");
        }
    }

    public static Location hub(String code, String name, double latitude, double longitude, Integer docks) {
        return new Location(code, name, LocationKind.HUB, latitude, longitude, docks);
    }

    public static Location pointOfInterest(String code, String name, double latitude, double longitude) {
        return new Location(code, name, LocationKind.POINT_OF_INTEREST, latitude, longitude, null);
    }

    public Location withDocks(int newDocks, int parkedVehicles) {
        if (!acceptsReturns()) {
            throw new BusinessRuleViolation("BR12", "Só os hubs têm lotação de docas.");
        }
        Location updated = hub(code, name, latitude, longitude, newDocks);
        if (newDocks < parkedVehicles) {
            throw new BusinessRuleViolation("BR12",
                    "A lotação não pode ser inferior às " + parkedVehicles + " bicicletas estacionadas neste hub.");
        }
        return updated;
    }

    public boolean acceptsReturns() {
        return kind == LocationKind.HUB;
    }

    public int freeDocks(int parkedVehicles) {
        if (!acceptsReturns()) {
            return 0;
        }
        return Math.max(0, docks - parkedVehicles);
    }

    public long distanceMetersTo(Location other) {
        double latitudeDelta = Math.toRadians(other.latitude - latitude);
        double longitudeDelta = Math.toRadians(other.longitude - longitude);
        double haversine = Math.pow(Math.sin(latitudeDelta / 2), 2)
                + Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(other.latitude))
                * Math.pow(Math.sin(longitudeDelta / 2), 2);
        return Math.round(2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(haversine)));
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolation(RULE, message);
        }
    }
}
