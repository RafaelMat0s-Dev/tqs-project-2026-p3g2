package pt.marazul.trip.application;

import java.time.LocalTime;

/** BR5: hora-limite de regresso e velocidade de ida e volta da versão do contrato em que a reserva foi feita. */
public interface ReturnDeadlinePort {
    Terms termsFor(int contractVersion);

    record Terms(LocalTime deadline, int roundTripSpeedKmh) {
    }
}
