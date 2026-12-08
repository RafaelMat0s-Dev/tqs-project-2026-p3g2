package pt.marazul.booking.domain;

import pt.marazul.shared.domain.BusinessRuleConflict;

public class ReservationLifecycleConflict extends BusinessRuleConflict {
    public ReservationLifecycleConflict(String message) {
        super(Reservation.LIFECYCLE_RULE, message);
    }
}
