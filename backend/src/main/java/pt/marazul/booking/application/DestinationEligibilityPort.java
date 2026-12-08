package pt.marazul.booking.application;

import java.util.Optional;

public interface DestinationEligibilityPort {
    /** Carga mínima (%) para ir do hub ao destino; vazio se não houver percurso conhecido. */
    Optional<Integer> requiredBatteryPercentage(String hubId, String destination);
}
