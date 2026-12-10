package pt.marazul.fleet.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.fleet.domain.VehicleStatus;

public interface FleetVehicleJpaRepository extends JpaRepository<FleetVehicleEntity, UUID> {
    Optional<FleetVehicleEntity> findByCode(String code);

    @Query("select v from FleetVehicleEntity v where (:status is null or v.status = :status) "
            + "and (:hub is null or v.baseHubCode = :hub) order by v.code")
    List<FleetVehicleEntity> search(@Param("status") VehicleStatus status, @Param("hub") String hub);

    @Query("select new pt.marazul.fleet.infrastructure.StatusCount(v.status, count(v)) "
            + "from FleetVehicleEntity v group by v.status")
    List<StatusCount> countGroupedByStatus();

    @Query("select count(v) from FleetVehicleEntity v where v.batteryPercentage < :minimum")
    long countBelowBattery(@Param("minimum") int minimum);

    @Transactional
    @Modifying
    @Query("update FleetVehicleEntity v set v.batteryPercentage = :pct, v.lastReadingAt = :at "
            + "where v.code = :code and (v.lastReadingAt is null or v.lastReadingAt < :at)")
    int updateBatteryIfNewer(@Param("code") String code, @Param("pct") int pct, @Param("at") Instant at);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update fleet_vehicle set status = :to, version = version + 1 where id = :id and status = :from",
            nativeQuery = true)
    int changeStatus(@Param("id") UUID id, @Param("from") String from, @Param("to") String to);

    @Transactional
    @Modifying
    @Query(value = "update fleet_vehicle set maintenance_pending = true where id = :id and status = 'IN_USE'",
            nativeQuery = true)
    int markMaintenancePending(@Param("id") UUID id);

    @Transactional
    @Modifying
    @Query(value = "update fleet_vehicle set maintenance_pending = false where id = :id and status = 'IN_USE'",
            nativeQuery = true)
    int clearMaintenancePending(@Param("id") UUID id);

    @Transactional
    @Modifying
    @Query(value = "update fleet_vehicle set status = case when maintenance_pending then 'MAINTENANCE' "
            + "else 'AVAILABLE' end, maintenance_pending = false, version = version + 1 "
            + "where id = :id and status = 'IN_USE'", nativeQuery = true)
    int finishTrip(@Param("id") UUID id);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update fleet_vehicle set status = case when maintenance_pending then 'MAINTENANCE' "
            + "else 'AVAILABLE' end, base_hub_code = :hub, maintenance_pending = false, version = version + 1 "
            + "where id = :id and status = 'IN_USE'", nativeQuery = true)
    int finishTripAt(@Param("id") UUID id, @Param("hub") String hubCode);
}
