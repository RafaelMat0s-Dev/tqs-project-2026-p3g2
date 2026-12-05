package pt.marazul.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Instant;
import java.util.List;

@Service
public class DueReservationActivator {
    private static final Logger log = LoggerFactory.getLogger(DueReservationActivator.class);
    private static final String NO_RULE = "none";

    private final ReservationRepository reservations;
    private final ReservationActivationService activation;

    public DueReservationActivator(ReservationRepository reservations, ReservationActivationService activation) {
        this.reservations = reservations;
        this.activation = activation;
    }

    public int activateDue(Instant now) {
        List<Reservation> due = reservations.findReservedInPickupWindow(now);
        activation.forgetResolved(due.stream().map(Reservation::id).toList());
        int activated = 0;
        for (Reservation reservation : due) {
            if (activateIsolated(reservation)) {
                activated++;
            }
        }
        return activated;
    }

    private boolean activateIsolated(Reservation reservation) {
        try {
            return activation.activateDue(reservation.id());
        } catch (RuntimeException failure) {
            log.atWarn()
                    .addKeyValue("reservationId", reservation.id())
                    .addKeyValue("vehicleId", reservation.vehicleId())
                    .addKeyValue("rule", failure instanceof BusinessRuleViolation violation ? violation.rule() : NO_RULE)
                    .log("A ativação da reserva falhou");
            return false;
        }
    }
}
