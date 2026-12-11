package pt.marazul.maintenance.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.maintenance.application.TicketRepository;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Technician;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.maintenance.domain.TicketState;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JdbcTicketRepositoryIT {
    private static final Instant OPENED = Instant.parse("2026-12-08T10:15:30Z");

    @Autowired TicketRepository repository;
    @Autowired JdbcTemplate jdbc;

    private Ticket ticket(UUID vehicleId, String code, Instant deadline) {
        return new Ticket(UUID.randomUUID(), vehicleId, code, Severity.CRITICAL, "Travão avariado", OPENED,
                deadline, TicketState.OPEN, null, null, null);
    }

    @Test
    void savesAndReadsBackAnOpenTicket() {
        UUID vehicleId = UUID.randomUUID();
        Ticket saved = ticket(vehicleId, "BIC-001", OPENED.plusSeconds(3600));

        repository.save(saved);

        assertThat(repository.hasOpenTicketFor(vehicleId)).isTrue();
        assertThat(repository.hasOpenTicketFor(UUID.randomUUID())).isFalse();
        assertThat(repository.findOpenOrderedByDeadline()).contains(saved);
    }

    @Test
    void listsOpenTicketsByDeadline() {
        Ticket late = ticket(UUID.randomUUID(), "BIC-002", OPENED.plusSeconds(7200));
        Ticket early = ticket(UUID.randomUUID(), "BIC-003", OPENED.plusSeconds(600));
        Ticket middle = ticket(UUID.randomUUID(), "BIC-004", OPENED.plusSeconds(3600));
        repository.save(late);
        repository.save(early);
        repository.save(middle);
        Set<UUID> mine = Set.of(late.id(), early.id(), middle.id());

        List<Ticket> ordered = repository.findOpenOrderedByDeadline().stream()
                .filter(t -> mine.contains(t.id())).toList();

        assertThat(ordered).containsExactly(early, middle, late);
    }

    @Test
    void secondOpenTicketForTheSameBikeIsAConflict() {
        UUID vehicleId = UUID.randomUUID();
        repository.save(ticket(vehicleId, "BIC-005", OPENED.plusSeconds(3600)));

        assertThatThrownBy(() -> repository.save(ticket(vehicleId, "BIC-005", OPENED.plusSeconds(7200))))
                .isInstanceOf(BusinessRuleConflict.class)
                .hasMessage("A bicicleta BIC-005 já tem um bilhete aberto.")
                .extracting("rule").isEqualTo("TICKET_ALREADY_OPEN");
    }

    @Test
    void updateAssigneeIsReadBack() {
        Technician nidia = new Technician(UUID.randomUUID(), "Nídia Tavares");
        Ticket saved = ticket(UUID.randomUUID(), "BIC-006", OPENED.plusSeconds(3600));
        repository.save(saved);

        repository.updateAssignee(saved.assignTo(nidia));

        assertThat(repository.findOpenById(saved.id())).contains(saved.assignTo(nidia));
        assertThat(repository.findOpenById(saved.id()).orElseThrow().assignee()).isEqualTo(nidia);
    }

    @Test
    void findOpenAssignedToListsOnlyThatTechnicianByDeadline() {
        Technician nidia = new Technician(UUID.randomUUID(), "Nídia Tavares");
        Technician bruno = new Technician(UUID.randomUUID(), "Bruno Reis");
        Ticket lateOpenedFirst = ticket(UUID.randomUUID(), "BIC-007", OPENED.plusSeconds(7200)).assignTo(nidia);
        Ticket earlyOpenedLast = ticket(UUID.randomUUID(), "BIC-008", OPENED.plusSeconds(600)).assignTo(nidia);
        Ticket other = ticket(UUID.randomUUID(), "BIC-009", OPENED.plusSeconds(1800)).assignTo(bruno);
        for (Ticket t : List.of(lateOpenedFirst, earlyOpenedLast, other)) {
            repository.save(t.assignTo(null));
            repository.updateAssignee(t);
        }

        assertThat(repository.findOpenAssignedTo(nidia.id())).containsExactly(earlyOpenedLast, lateOpenedFirst);
    }

    @Test
    void findOpenByIdIsEmptyForUnknownId() {
        assertThat(repository.findOpenById(UUID.randomUUID())).isEmpty();
    }

    private static final Instant CLOSED_AT = OPENED.plusSeconds(1800);
    private static final Technician NIDIA = new Technician(UUID.randomUUID(), "Nídia Tavares");

    private Ticket savedAssigned(String code) {
        Ticket assigned = ticket(UUID.randomUUID(), code, OPENED.plusSeconds(3600)).assignTo(NIDIA);
        repository.save(assigned);
        return assigned;
    }

    @Test
    void closeStoresStateTimeAndResolution() {
        Ticket assigned = savedAssigned("BIC-010");
        Ticket closed = assigned.close("substituído o travão traseiro", CLOSED_AT);

        assertThat(repository.close(closed)).isTrue();

        assertThat(repository.findOpenById(assigned.id())).isEmpty();
        assertThat(repository.findOpenOrderedByDeadline()).extracting(Ticket::id).doesNotContain(assigned.id());
        assertThat(repository.findOpenAssignedTo(NIDIA.id())).extracting(Ticket::id).doesNotContain(assigned.id());
        assertThat(repository.hasOpenTicketFor(assigned.vehicleId())).isFalse();
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT state, closed_at, resolution FROM maintenance_ticket WHERE id = ?", assigned.id());
        assertThat(row.get("state")).isEqualTo("CLOSED");
        assertThat(((Timestamp) row.get("closed_at")).toInstant()).isEqualTo(CLOSED_AT);
        assertThat(row.get("resolution")).isEqualTo("substituído o travão traseiro");
    }

    @Test
    void closeOfAnAlreadyClosedTicketWritesNothing() {
        Ticket assigned = savedAssigned("BIC-011");
        assertThat(repository.close(assigned.close("feito", CLOSED_AT))).isTrue();

        assertThat(repository.close(assigned.close("outra vez", CLOSED_AT.plusSeconds(60)))).isFalse();
    }

    @Test
    void closeByAnotherTechnicianWritesNothing() {
        Ticket assigned = savedAssigned("BIC-012");
        Technician bruno = new Technician(UUID.randomUUID(), "Bruno Reis");
        Ticket closedByBruno = assigned.assignTo(bruno).close("feito", CLOSED_AT);

        assertThat(repository.close(closedByBruno)).isFalse();
        assertThat(repository.findOpenById(assigned.id())).contains(assigned);
    }

    @Test
    void aVehicleCanHaveANewTicketAfterTheOldOneIsClosed() {
        Ticket assigned = savedAssigned("BIC-013");
        repository.close(assigned.close("feito", CLOSED_AT));

        Ticket next = ticket(assigned.vehicleId(), "BIC-013", OPENED.plusSeconds(7200));
        repository.save(next);

        assertThat(repository.findOpenById(next.id())).contains(next);
    }

    @Test
    void updateAssigneeOfAClosedTicketWritesNothing() {
        Ticket assigned = savedAssigned("BIC-014");
        repository.close(assigned.close("feito", CLOSED_AT));

        assertThat(repository.updateAssignee(assigned.assignTo(new Technician(UUID.randomUUID(), "Bruno Reis"))))
                .isFalse();
    }
}
