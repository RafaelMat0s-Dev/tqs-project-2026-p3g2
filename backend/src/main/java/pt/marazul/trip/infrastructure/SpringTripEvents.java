package pt.marazul.trip.infrastructure;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import pt.marazul.trip.api.TripEnded;
import pt.marazul.trip.application.ReservationSnapshot;
import pt.marazul.trip.application.ReturnableTripPort;
import pt.marazul.trip.application.TripEventsPort;
import pt.marazul.trip.domain.TripReturn;

@Component
class SpringTripEvents implements TripEventsPort {
    private final ApplicationEventPublisher publisher;

    SpringTripEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void tripEnded(ReturnableTripPort.ReturnableTrip trip, ReservationSnapshot reservation, TripReturn tripReturn) {
        publisher.publishEvent(new TripEnded(trip.id(), trip.reservationId(), trip.guestId(), trip.vehicleId(),
                tripReturn.hubCode(), tripReturn.startedAt(), tripReturn.endedAt(), tripReturn.contractVersion(),
                tripReturn.chargeCents(), tripReturn.charge().surchargeCents(), reservation.depositCents(),
                reservation.paymentAuthorizationId()));
    }
}
