package pt.marazul.network.application;

import java.util.Map;

public interface ParkedVehiclesPort {
    /** Número de veículos estacionados em cada hub, indexado pelo código do hub. */
    Map<String, Integer> parkedByHub();
}
