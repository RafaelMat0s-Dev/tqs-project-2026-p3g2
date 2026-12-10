package pt.marazul.fleet.infrastructure;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import pt.marazul.fleet.application.VehicleRepository;
import pt.marazul.fleet.domain.Vehicle;
import pt.marazul.fleet.domain.VehicleStatus;
import pt.marazul.shared.domain.BusinessRuleConflict;

@Repository
public class JpaVehicleRepository implements VehicleRepository {
    private final FleetVehicleJpaRepository jpa;
    private final Clock clock;

    public JpaVehicleRepository(FleetVehicleJpaRepository jpa, Clock clock) {
        this.jpa = jpa;
        this.clock = clock;
    }

    @Override
    public Vehicle save(Vehicle vehicle) {
        if (jpa.existsById(vehicle.id())) {
            return findById(vehicle.id()).orElseThrow();
        }
        FleetVehicleEntity entity = new FleetVehicleEntity(vehicle.id(), clock.instant());
        entity.copyFrom(vehicle);
        try {
            return jpa.saveAndFlush(entity).toDomain();
        } catch (DataIntegrityViolationException e) {
            if (!(e.getMostSpecificCause() instanceof SQLException sql) || !"23505".equals(sql.getSQLState())) {
                throw e;
            }
            throw new BusinessRuleConflict("VEHICLE_CODE",
                    "Já existe um veículo com o código " + vehicle.code() + ".");
        }
    }

    @Override
    public boolean changeStatus(UUID id, VehicleStatus from, VehicleStatus to) {
        return jpa.changeStatus(id, from.name(), to.name()) > 0;
    }

    @Override
    public boolean markMaintenancePending(UUID id) {
        return jpa.markMaintenancePending(id) > 0;
    }

    @Override
    public boolean clearMaintenancePending(UUID id) {
        return jpa.clearMaintenancePending(id) > 0;
    }

    @Override
    public boolean finishTrip(UUID id) {
        return jpa.finishTrip(id) > 0;
    }

    @Override
    public boolean finishTripAt(UUID id, String hubCode) {
        return jpa.finishTripAt(id, hubCode) > 0;
    }

    @Override
    public Optional<Vehicle> findById(UUID id) {
        return jpa.findById(id).map(FleetVehicleEntity::toDomain);
    }

    @Override
    public Optional<Vehicle> findByCode(String code) {
        return jpa.findByCode(code).map(FleetVehicleEntity::toDomain);
    }

    @Override
    public List<Vehicle> list(Optional<VehicleStatus> status, Optional<String> hub) {
        return jpa.search(status.orElse(null), hub.orElse(null)).stream()
                .map(FleetVehicleEntity::toDomain).toList();
    }

    @Override
    public Map<VehicleStatus, Long> countByStatus() {
        Map<VehicleStatus, Long> counts = new EnumMap<>(VehicleStatus.class);
        jpa.countGroupedByStatus().forEach(row -> counts.put(row.status(), row.total()));
        return counts;
    }

    @Override
    public long countBelowBattery(int minimum) {
        return jpa.countBelowBattery(minimum);
    }

    @Override
    public boolean updateBatteryIfNewer(String code, int pct, Instant readingAt) {
        return jpa.updateBatteryIfNewer(code, pct, readingAt) > 0;
    }
}
