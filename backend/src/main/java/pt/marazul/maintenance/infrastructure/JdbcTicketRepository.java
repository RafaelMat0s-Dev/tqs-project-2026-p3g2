package pt.marazul.maintenance.infrastructure;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pt.marazul.maintenance.application.TicketRepository;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.maintenance.domain.TicketState;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Repository
class JdbcTicketRepository implements TicketRepository {
    private static final String INSERT = """
            INSERT INTO maintenance_ticket (id, vehicle_id, vehicle_code, severity, description, state, opened_at, deadline)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String HAS_OPEN = """
            SELECT EXISTS (SELECT 1 FROM maintenance_ticket WHERE vehicle_id = ? AND state = 'OPEN')
            """;
    private static final String FIND_OPEN = """
            SELECT id, vehicle_id, vehicle_code, severity, description, state, opened_at, deadline
            FROM maintenance_ticket
            WHERE state = 'OPEN'
            ORDER BY deadline, id
            """;

    private final JdbcTemplate jdbc;

    JdbcTicketRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(Ticket ticket) {
        try {
            jdbc.update(INSERT, ticket.id(), ticket.vehicleId(), ticket.vehicleCode(), ticket.severity().name(),
                    ticket.description(), ticket.state().name(),
                    OffsetDateTime.ofInstant(ticket.openedAt(), ZoneOffset.UTC),
                    OffsetDateTime.ofInstant(ticket.deadline(), ZoneOffset.UTC));
        } catch (DuplicateKeyException exception) {
            throw new BusinessRuleConflict("TICKET_ALREADY_OPEN",
                    "A bicicleta " + ticket.vehicleCode() + " já tem um bilhete aberto.");
        }
    }

    @Override
    public boolean hasOpenTicketFor(UUID vehicleId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(HAS_OPEN, Boolean.class, vehicleId));
    }

    @Override
    public List<Ticket> findOpenOrderedByDeadline() {
        return jdbc.query(FIND_OPEN, JdbcTicketRepository::map);
    }

    private static Ticket map(ResultSet rs, int row) throws SQLException {
        return new Ticket(
                rs.getObject("id", UUID.class),
                rs.getObject("vehicle_id", UUID.class),
                rs.getString("vehicle_code"),
                Severity.valueOf(rs.getString("severity")),
                rs.getString("description"),
                rs.getObject("opened_at", OffsetDateTime.class).toInstant(),
                rs.getObject("deadline", OffsetDateTime.class).toInstant(),
                TicketState.valueOf(rs.getString("state")));
    }
}
