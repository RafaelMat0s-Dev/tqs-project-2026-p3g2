package pt.marazul.maintenance.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Technician;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.shared.domain.BusinessRuleViolation;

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
    private static final Technician NIDIA = new Technician(UUID.fromString("00000000-0000-0000-0000-0000000000a1"),
            "Nídia Tavares");
    private static final String NIDIA_EMAIL = "nidia@marazul.test";

    private final List<Technician> technicians = new ArrayList<>(List.of(NIDIA));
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

            @Override
            public Optional<Ticket> findOpenById(UUID id) {
                return saved.stream().filter(t -> t.id().equals(id)).findFirst();
            }

            @Override
            public void updateAssignee(Ticket ticket) {
                saved.replaceAll(t -> t.id().equals(ticket.id()) ? ticket : t);
            }

            @Override
            public List<Ticket> findOpenAssignedTo(UUID technicianId) {
                return saved.stream()
                        .filter(t -> t.assignee() != null && t.assignee().id().equals(technicianId))
                        .sorted(Comparator.comparing(Ticket::deadline).thenComparing(Ticket::id)).toList();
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
        TechnicianDirectory directory = new TechnicianDirectory() {
            @Override
            public List<Technician> active() {
                return List.copyOf(technicians);
            }

            @Override
            public Optional<Technician> findActive(UUID id) {
                return technicians.stream().filter(t -> t.id().equals(id)).findFirst();
            }

            @Override
            public Optional<Technician> findActiveByEmail(String email) {
                return NIDIA_EMAIL.equals(email) ? Optional.of(NIDIA) : Optional.empty();
            }
        };
        return new TicketService(repository, fleet, hours, events, directory, clock);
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

    private Ticket savedTicket(String code, int slaHours) {
        Ticket ticket = Ticket.open(UUID.randomUUID(), UUID.randomUUID(), code, Severity.NORMAL, "Avaria", START,
                slaHours, LISBON);
        saved.add(ticket);
        return ticket;
    }

    @Test
    void assignStoresTheTechnician() {
        Ticket ticket = savedTicket("MAR-010", 4);

        ListedTicket listed = service.assign(ticket.id(), NIDIA.id());

        assertThat(listed.ticket().assignee()).isEqualTo(NIDIA);
        assertThat(listed.overdue()).isFalse();
        assertThat(saved).containsExactly(ticket.assignTo(NIDIA));
    }

    @Test
    void assignUnknownTicketThrowsTicketNotFound() {
        assertThatThrownBy(() -> service.assign(UUID.randomUUID(), NIDIA.id()))
                .isInstanceOf(TicketNotFound.class);
    }

    @Test
    void assignToNonTechnicianIsRefusedWithAssigneeNotTechnician() {
        Ticket ticket = savedTicket("MAR-010", 4);

        assertThatThrownBy(() -> service.assign(ticket.id(), UUID.randomUUID()))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        e -> assertThat(e.rule()).isEqualTo("ASSIGNEE_NOT_TECHNICIAN"));

        assertThat(saved).containsExactly(ticket);
    }

    @Test
    void listMineReturnsOnlyTheTechniciansTicketsWithOverdue() {
        Ticket mine = savedTicket("MAR-010", 1).assignTo(NIDIA);
        saved.set(0, mine);
        savedTicket("MAR-011", 4);
        clock = Clock.fixed(mine.deadline().plusSeconds(60), LISBON);
        service = build();

        List<ListedTicket> listed = service.listMine(NIDIA_EMAIL);

        assertThat(listed).hasSize(1);
        assertThat(listed.get(0).ticket().id()).isEqualTo(mine.id());
        assertThat(listed.get(0).overdue()).isTrue();
    }

    @Test
    void listMineForUnknownEmailIsEmpty() {
        saved.add(savedTicket("MAR-010", 4).assignTo(NIDIA));

        assertThat(service.listMine("ninguem@marazul.test")).isEmpty();
    }

    @Test
    void techniciansComeFromTheDirectory() {
        assertThat(service.technicians()).containsExactly(NIDIA);
    }
}
