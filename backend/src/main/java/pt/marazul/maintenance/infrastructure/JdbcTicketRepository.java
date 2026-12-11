package pt.marazul.maintenance.infrastructure;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pt.marazul.maintenance.application.TicketRepository;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Technician;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.maintenance.domain.TicketState;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcTicketRepository implements TicketRepository {
    private static final String INSERT = """
            INSERT INTO maintenance_ticket (id, vehicle_id, vehicle_code, severity, description, state, opened_at, deadline,
                    assignee_id, assignee_name)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String HAS_OPEN = """
            SELECT EXISTS (SELECT 1 FROM maintenance_ticket WHERE vehicle_id = ? AND state = 'OPEN')
            """;
    private static final String FIND_OPEN = """
            SELECT id, vehicle_id, vehicle_code, severity, description, state, opened_at, deadline,
                   assignee_id, assignee_name, closed_at, resolution
            FROM maintenance_ticket
            WHERE state = 'OPEN'
            ORDER BY deadline, id
            """;

    private static final String FIND_OPEN_BY_ID = """
            SELECT id, vehicle_id, vehicle_code, severity, description, state, opened_at, deadline,
                   assignee_id, assignee_name, closed_at, resolution
            FROM maintenance_ticket
            WHERE id = ? AND state = 'OPEN'
            """;
    private static final String FIND_OPEN_ASSIGNED = """
            SELECT id, vehicle_id, vehicle_code, severity, description, state, opened_at, deadline,
                   assignee_id, assignee_name, closed_at, resolution
            FROM maintenance_ticket
            WHERE assignee_id = ? AND state = 'OPEN'
            ORDER BY deadline, id
            """;
    private static final String UPDATE_ASSIGNEE = """
            UPDATE maintenance_ticket SET assignee_id = ?, assignee_name = ? WHERE id = ? AND state = 'OPEN'
            """;

    private static final String CLOSE = """
            UPDATE maintenance_ticket SET state = 'CLOSED', closed_at = ?, resolution = ?
            WHERE id = ? AND state = 'OPEN' AND assignee_id = ?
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
                    OffsetDateTime.ofInstant(ticket.deadline(), ZoneOffset.UTC),
                    ticket.assignee() == null ? null : ticket.assignee().id(),
                    ticket.assignee() == null ? null : ticket.assignee().name());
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

    @Override
    public Optional<Ticket> findOpenById(UUID id) {
        return jdbc.query(FIND_OPEN_BY_ID, JdbcTicketRepository::map, id).stream().findFirst();
    }

    @Override
    public boolean updateAssignee(Ticket ticket) {
        return jdbc.update(UPDATE_ASSIGNEE,
                ticket.assignee() == null ? null : ticket.assignee().id(),
                ticket.assignee() == null ? null : ticket.assignee().name(),
                ticket.id()) == 1;
    }

    @Override
    public boolean close(Ticket closed) {
        if (closed.assignee() == null || closed.closedAt() == null) {
            return false;
        }
        return jdbc.update(CLOSE, OffsetDateTime.ofInstant(closed.closedAt(), ZoneOffset.UTC), closed.resolution(),
                closed.id(), closed.assignee().id()) == 1;
    }

    @Override
    public List<Ticket> findOpenAssignedTo(UUID technicianId) {
        return jdbc.query(FIND_OPEN_ASSIGNED, JdbcTicketRepository::map, technicianId);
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
                TicketState.valueOf(rs.getString("state")),
                assignee(rs),
                closedAt(rs),
                rs.getString("resolution"));
    }

    private static Instant closedAt(ResultSet rs) throws SQLException {
        OffsetDateTime closedAt = rs.getObject("closed_at", OffsetDateTime.class);
        return closedAt == null ? null : closedAt.toInstant();
    }

    private static Technician assignee(ResultSet rs) throws SQLException {
        UUID id = rs.getObject("assignee_id", UUID.class);
        return id == null ? null : new Technician(id, rs.getString("assignee_name"));
    }
}
