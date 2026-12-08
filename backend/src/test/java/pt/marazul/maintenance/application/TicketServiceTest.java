package pt.marazul.maintenance.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketServiceTest {

    private static final ZoneId LISBON = ZoneId.of("Europe/Lisbon");
    private static final Instant START = ZonedDateTime.of(2026, 12, 7, 8, 0, 0, 0, LISBON).toInstant();
    private static final UUID BIKE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final List<String> calls = new ArrayList<>();
    private final List<Ticket> saved = new ArrayList<>();
    private final List<Ticket> published = new ArrayList<>();
    private Clock clock = Clock.fixed(START, LISBON);
    private TicketService service;

    @BeforeEach
    void setUp() {
        service = build();
    }

    private TicketService build() {
        TicketRepository repository = new TicketRepository() {
            @Override
            public void save(Ticket ticket) {
                saved.add(ticket);
            }

            @Override
            public boolean hasOpenTicketFor(UUID vehicleId) {
                return saved.stream().anyMatch(t -> t.vehicleId().equals(vehicleId));
            }

            @Override
            public List<Ticket> findOpenOrderedByDeadline() {
                return saved.stream().sorted(Comparator.comparing(Ticket::deadline)).toList();
            }
        };
        MaintenanceFleet fleet = new MaintenanceFleet() {
            @Override
            public Optional<FleetVehicle> findByCode(String code) {
                return "MAR-001".equals(code) ? Optional.of(new FleetVehicle(BIKE_ID, code)) : Optional.empty();
            }

            @Override
            public void takeOutOfService(UUID vehicleId) {
                calls.add("fleet");
            }
        };
        SlaHours hours = severity -> switch (severity) {
            case CRITICAL -> 4;
            case NORMAL -> 8;
            case PLANNED -> 12;
        };
        TicketEvents events = ticket -> {
            calls.add("event");
            published.add(ticket);
        };
        return new TicketService(repository, fleet, hours, events, clock);
    }

    @Test
    void opensAndSavesTheTicketWithTheDeadlineOfItsSeverity() {
        Ticket ticket = service.open("MAR-001", Severity.CRITICAL, "Travão avariado");

        assertThat(ticket.deadline()).isEqualTo(ZonedDateTime.of(2026, 12, 7, 12, 0, 0, 0, LISBON).toInstant());
        assertThat(ticket.vehicleId()).isEqualTo(BIKE_ID);
        assertThat(saved).containsExactly(ticket);
    }

    @Test
    void publishesTheEventBeforeTakingTheBikeOutOfService() {
        service.open("MAR-001", Severity.NORMAL, "Pneu furado");

        assertThat(calls).containsExactly("event", "fleet");
    }

    @Test
    void unknownBikeIsNotFoundAndNothingIsSaved() {
        assertThatThrownBy(() -> service.open("MAR-999", Severity.NORMAL, "Pneu furado"))
                .isInstanceOf(TicketVehicleNotFound.class);

        assertThat(saved).isEmpty();
        assertThat(calls).isEmpty();
    }

    @Test
    void secondOpenTicketIsAConflictAndTheFleetIsUntouched() {
        service.open("MAR-001", Severity.NORMAL, "Pneu furado");
        calls.clear();

        assertThatThrownBy(() -> service.open("MAR-001", Severity.CRITICAL, "Outra avaria"))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        e -> assertThat(e.rule()).isEqualTo("TICKET_ALREADY_OPEN"));

        assertThat(saved).hasSize(1);
        assertThat(calls).isEmpty();
    }

    @Test
    void listOpenMarksOnlyThePastDeadlineAsOverdue() {
        Ticket early = Ticket.open(UUID.randomUUID(), UUID.randomUUID(), "MAR-010", Severity.CRITICAL, "A",
                START, 1, LISBON);
        Ticket late = Ticket.open(UUID.randomUUID(), UUID.randomUUID(), "MAR-011", Severity.NORMAL, "B",
                START, 4, LISBON);
        saved.add(early);
        saved.add(late);
        clock = Clock.fixed(early.deadline().plusSeconds(60), LISBON);
        service = build();

        List<ListedTicket> listed = service.listOpen();

        assertThat(listed).hasSize(2);
        assertThat(listed).filteredOn(l -> l.ticket().id().equals(early.id()))
                .extracting(ListedTicket::overdue).containsExactly(true);
        assertThat(listed).filteredOn(l -> l.ticket().id().equals(late.id()))
                .extracting(ListedTicket::overdue).containsExactly(false);
    }
}
