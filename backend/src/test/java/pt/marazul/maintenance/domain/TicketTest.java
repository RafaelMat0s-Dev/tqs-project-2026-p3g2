package pt.marazul.maintenance.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class TicketTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Lisbon");
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000033");
    private static final UUID VEHICLE_ID = UUID.fromString("00000000-0000-0000-0000-000000000017");

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(ZONE).toInstant();
    }

    private static Ticket open(String description, String openedAt) {
        return Ticket.open(ID, VEHICLE_ID, "B-17", Severity.CRITICAL, description, at(openedAt), 4, ZONE);
    }

    @ParameterizedTest(name = "agora {0}: em atraso = {1}")
    @CsvSource({
            "2026-12-07T11:59:59, false",
            "2026-12-07T12:00:00, false",
            "2026-12-07T12:00:01, true"
    })
    void overdue(String now, boolean expected) {
        Ticket ticket = open("Travão solto", "2026-12-07T08:00:00");

        assertThat(ticket.overdue(at(now))).isEqualTo(expected);
    }

    @Test
    void opensWithTheDeadlineAndOpenState() {
        Ticket ticket = open("Travão solto", "2026-12-07T08:00:00");

        assertThat(ticket.state()).isEqualTo(TicketState.OPEN);
        assertThat(ticket.deadline()).isEqualTo(at("2026-12-07T12:00:00"));
    }

    @ParameterizedTest
    @MethodSource("invalidDescriptions")
    void rejectsAnInvalidDescription(String description) {
        assertThatThrownBy(() -> open(description, "2026-12-07T08:00:00"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Stream<String> invalidDescriptions() {
        return Stream.of("", "   ", "a".repeat(501));
    }

    @Test
    void acceptsADescriptionOf500Characters() {
        assertThatCode(() -> open("a".repeat(500), "2026-12-07T08:00:00")).doesNotThrowAnyException();
    }

    @Test
    void assignToSetsTheTechnicianAndKeepsTheRest() {
        Ticket ticket = open("Travão solto", "2026-12-07T08:00:00");
        Technician technician = new Technician(UUID.randomUUID(), "Nídia Tavares");

        Ticket assigned = ticket.assignTo(technician);

        assertThat(ticket.assignee()).isNull();
        assertThat(assigned.assignee()).isEqualTo(technician);
        assertThat(assigned.id()).isEqualTo(ticket.id());
        assertThat(assigned.deadline()).isEqualTo(ticket.deadline());
        assertThat(assigned.state()).isEqualTo(ticket.state());
        assertThat(assigned.description()).isEqualTo(ticket.description());
    }

    @Test
    void assignToReplacesThePreviousTechnician() {
        Technician first = new Technician(UUID.randomUUID(), "Nídia Tavares");
        Technician second = new Technician(UUID.randomUUID(), "Bruno Reis");

        Ticket assigned = open("Travão solto", "2026-12-07T08:00:00").assignTo(first).assignTo(second);

        assertThat(assigned.assignee()).isEqualTo(second);
    }

    private static Ticket assignedCritical() {
        return open("Travão solto", "2026-12-07T08:00:00")
                .assignTo(new Technician(UUID.randomUUID(), "Nídia Tavares"));
    }

    @ParameterizedTest(name = "fechado às {0}: no prazo = {1}")
    @CsvSource({
            "2026-12-07T10:15:00, true",
            "2026-12-07T12:00:00, true",
            "2026-12-07T12:01:00, false"
    })
    void closesOnTimeUntilTheDeadline(String closedAt, boolean expectedOnTime) {
        Ticket closed = assignedCritical().close("substituído o travão traseiro", at(closedAt));

        assertThat(closed.state()).isEqualTo(TicketState.CLOSED);
        assertThat(closed.closedAt()).isEqualTo(at(closedAt));
        assertThat(closed.resolution()).isEqualTo("substituído o travão traseiro");
        assertThat(closed.onTime()).isEqualTo(expectedOnTime);
    }

    @ParameterizedTest
    @MethodSource("invalidResolutions")
    void rejectsAnInvalidResolution(String resolution) {
        Ticket ticket = assignedCritical();

        assertThatThrownBy(() -> ticket.close(resolution, at("2026-12-07T10:15:00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Stream<String> invalidResolutions() {
        return Stream.of(null, "", "   ", "a".repeat(501));
    }

    @Test
    void acceptsAResolutionOf500Characters() {
        Ticket ticket = assignedCritical();

        assertThatCode(() -> ticket.close("a".repeat(500), at("2026-12-07T10:15:00"))).doesNotThrowAnyException();
    }

    @Test
    void cannotCloseAClosedTicket() {
        Ticket closed = assignedCritical().close("feito", at("2026-12-07T10:15:00"));

        assertThatThrownBy(() -> closed.close("outra vez", at("2026-12-07T11:00:00")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cannotCloseAnUnassignedTicket() {
        Ticket ticket = open("Travão solto", "2026-12-07T08:00:00");

        assertThatThrownBy(() -> ticket.close("feito", at("2026-12-07T10:15:00")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cannotAssignAClosedTicket() {
        Ticket closed = assignedCritical().close("feito", at("2026-12-07T10:15:00"));

        assertThatThrownBy(() -> closed.assignTo(new Technician(UUID.randomUUID(), "Bruno Reis")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anOpenTicketIsNotOnTime() {
        assertThat(assignedCritical().onTime()).isFalse();
    }
}
