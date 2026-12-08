package pt.marazul.maintenance.infrastructure;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import pt.marazul.maintenance.api.TicketOpened;
import pt.marazul.maintenance.application.TicketEvents;
import pt.marazul.maintenance.domain.Ticket;

@Component
class SpringTicketEvents implements TicketEvents {
    private final ApplicationEventPublisher publisher;

    SpringTicketEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void opened(Ticket ticket) {
        publisher.publishEvent(new TicketOpened(ticket.id(), ticket.vehicleId(), ticket.vehicleCode(),
                ticket.severity().name(), ticket.openedAt(), ticket.deadline()));
    }
}
