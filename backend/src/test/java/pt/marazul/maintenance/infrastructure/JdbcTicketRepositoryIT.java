package pt.marazul.maintenance.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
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

    private Ticket ticket(UUID vehicleId, String code, Instant deadline) {
        return new Ticket(UUID.randomUUID(), vehicleId, code, Severity.CRITICAL, "Travão avariado", OPENED,
                deadline, TicketState.OPEN, null);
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
}
