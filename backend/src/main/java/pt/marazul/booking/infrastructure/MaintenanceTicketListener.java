package pt.marazul.booking.infrastructure;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.maintenance.api.TicketOpened;

@Component
class MaintenanceTicketListener {
    private final ReservationService reservations;

    MaintenanceTicketListener(ReservationService reservations) {
        this.reservations = reservations;
    }

    @EventListener
    void on(TicketOpened event) {
        reservations.cancelForMaintenance(event.vehicleId());
    }
}
