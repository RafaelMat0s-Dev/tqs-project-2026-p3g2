package pt.marazul.autonomy.application;

import java.util.Optional;

public interface DistancePort {
    /** Distância do troço em metros; vazio se não houver troço em nenhum sentido. */
    Optional<Integer> distanceMeters(String fromCode, String toCode);
}
