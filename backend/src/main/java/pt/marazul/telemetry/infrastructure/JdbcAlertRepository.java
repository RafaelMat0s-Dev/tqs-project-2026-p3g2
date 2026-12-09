package pt.marazul.telemetry.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import pt.marazul.telemetry.application.AlertRepository;
import pt.marazul.telemetry.domain.Alert;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcAlertRepository implements AlertRepository {
    private static final String COLUMNS = "id, vehicle_code, hub_id, detected_at, acknowledged_by, acknowledged_at";
    private static final RowMapper<Alert> MAPPER = (rs, row) -> new Alert(
            rs.getObject("id", UUID.class),
            rs.getString("vehicle_code"),
            rs.getString("hub_id"),
            rs.getObject("detected_at", OffsetDateTime.class).toInstant(),
            rs.getString("acknowledged_by"),
            Optional.ofNullable(rs.getObject("acknowledged_at", OffsetDateTime.class))
                    .map(OffsetDateTime::toInstant).orElse(null));

    private final JdbcTemplate jdbc;

    JdbcAlertRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Alert> openIfNone(Alert alert) {
        int inserted = jdbc.update("""
                INSERT INTO telemetry_alert (id, vehicle_code, hub_id, detected_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (vehicle_code) WHERE acknowledged_at IS NULL DO NOTHING
                """, alert.id(), alert.vehicleCode(), alert.hubId(), utc(alert.detectedAt()));
        return inserted > 0 ? Optional.of(alert) : Optional.empty();
    }

    @Override
    public Optional<Alert> findById(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM telemetry_alert WHERE id = ?", MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public List<Alert> findOpen() {
        return jdbc.query("SELECT " + COLUMNS
                + " FROM telemetry_alert WHERE acknowledged_at IS NULL ORDER BY detected_at DESC", MAPPER);
    }

    @Override
    public boolean acknowledge(UUID id, String by, Instant at) {
        return jdbc.update("UPDATE telemetry_alert SET acknowledged_by = ?, acknowledged_at = ? "
                + "WHERE id = ? AND acknowledged_at IS NULL", by, utc(at), id) > 0;
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
