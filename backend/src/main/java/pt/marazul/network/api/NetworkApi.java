package pt.marazul.network.api;

import java.util.Optional;

public interface NetworkApi {
    /** Consumo do troço em décimas de ponto percentual (14,1 pp = 141); vazio se não houver troço em nenhum sentido. */
    Optional<Integer> consumptionTenthsPp(String fromCode, String toCode);

    /** Distância do troço em metros, igual nos dois sentidos; vazio se não houver troço em nenhum sentido. */
    Optional<Integer> distanceMeters(String fromCode, String toCode);

    Optional<NetworkLocation> location(String code);

    Optional<HubOccupancy> lockForReturn(String code);

    Optional<NearbyHub> nearestHubWithFreeDocks(String code, long radiusMeters);
}
