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
}
