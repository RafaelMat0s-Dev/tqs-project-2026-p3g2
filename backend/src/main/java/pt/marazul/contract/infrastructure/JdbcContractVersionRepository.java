package pt.marazul.contract.infrastructure;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pt.marazul.contract.application.ContractVersionRepository;
import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.contract.domain.ContractVersion;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
class JdbcContractVersionRepository implements ContractVersionRepository {
    private static final String SELECT = """
            SELECT version, effective_from, unlock_fee_cents, per_minute_cents, deposit_cents,
                   surcharge_per_minute_cents, surcharge_tolerance_minutes, surcharge_cap_cents,
                   sla_critical_hours, sla_normal_hours, sla_planned_hours,
                   minimum_battery_percentage, pickup_window_minutes, max_duration_minutes, minimum_age, adult_age,
                   consumption_hundredths_per_km, consumption_hundredths_per_climb_meter, autonomy_margin_tenths_pp,
                   return_deadline, round_trip_speed_kmh, published_by, published_at
            FROM contract_version
            """;
    private static final String FIND_ALL = SELECT + "ORDER BY version";
    private static final String FIND_IN_FORCE_AT = SELECT
            + "WHERE effective_from <= ? ORDER BY effective_from DESC LIMIT 1";
    private static final String INSERT = """
            INSERT INTO contract_version
                (version, effective_from, unlock_fee_cents, per_minute_cents, deposit_cents,
                 surcharge_per_minute_cents, surcharge_tolerance_minutes, surcharge_cap_cents,
                 sla_critical_hours, sla_normal_hours, sla_planned_hours,
                 minimum_battery_percentage, pickup_window_minutes, max_duration_minutes, minimum_age, adult_age,
                 consumption_hundredths_per_km, consumption_hundredths_per_climb_meter, autonomy_margin_tenths_pp,
                 return_deadline, round_trip_speed_kmh, published_by, published_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbc;

    JdbcContractVersionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ContractVersion> findAll() {
        return jdbc.query(FIND_ALL, JdbcContractVersionRepository::map);
    }

    @Override
    public Optional<ContractVersion> findInForceAt(Instant instant) {
        return jdbc.query(FIND_IN_FORCE_AT, JdbcContractVersionRepository::map,
                OffsetDateTime.ofInstant(instant, ZoneOffset.UTC)).stream().findFirst();
    }

    private static ContractVersion map(ResultSet rs, int row) throws SQLException {
        Instant effectiveFrom = rs.getObject("effective_from", OffsetDateTime.class).toInstant();
        OffsetDateTime publishedAt = rs.getObject("published_at", OffsetDateTime.class);
        return new ContractVersion(
                rs.getInt("version"),
                effectiveFrom,
                new ContractTerms(
                        rs.getInt("unlock_fee_cents"),
                        rs.getInt("per_minute_cents"),
                        rs.getInt("deposit_cents"),
                        rs.getInt("surcharge_per_minute_cents"),
                        rs.getInt("surcharge_tolerance_minutes"),
                        rs.getInt("surcharge_cap_cents"),
                        rs.getInt("sla_critical_hours"),
                        rs.getInt("sla_normal_hours"),
                        rs.getInt("sla_planned_hours"),
                        rs.getInt("minimum_battery_percentage"),
                        rs.getInt("pickup_window_minutes"),
                        rs.getInt("max_duration_minutes"),
                        rs.getInt("minimum_age"),
                        rs.getInt("adult_age"),
                        rs.getInt("consumption_hundredths_per_km"),
                        rs.getInt("consumption_hundredths_per_climb_meter"),
                        rs.getInt("autonomy_margin_tenths_pp"),
                        rs.getObject("return_deadline", LocalTime.class),
                        rs.getInt("round_trip_speed_kmh")),
                rs.getString("published_by"),
                publishedAt != null ? publishedAt.toInstant() : effectiveFrom);
    }

    @Override
    public void save(ContractVersion version) {
        ContractTerms terms = version.terms();
        try {
            jdbc.update(INSERT, version.number(), OffsetDateTime.ofInstant(version.effectiveFrom(), ZoneOffset.UTC),
                    terms.unlockFeeCents(), terms.perMinuteCents(), terms.depositCents(),
                    terms.surchargePerMinuteCents(), terms.surchargeToleranceMinutes(), terms.surchargeCapCents(),
                    terms.slaCriticalHours(), terms.slaNormalHours(), terms.slaPlannedHours(),
                    terms.minimumBatteryPercentage(), terms.pickupWindowMinutes(), terms.maxDurationMinutes(), terms.minimumAge(), terms.adultAge(),
                    terms.consumptionHundredthsPerKm(), terms.consumptionHundredthsPerClimbMeter(), terms.autonomyMarginTenthsPp(),
                    terms.returnDeadline(), terms.roundTripSpeedKmh(),
                    version.author(), OffsetDateTime.ofInstant(version.publishedAt(), ZoneOffset.UTC));
        } catch (DuplicateKeyException exception) {
            throw new BusinessRuleConflict("BR10", "Outra versão do contrato foi publicada entretanto; volte a tentar.");
        }
    }
}
