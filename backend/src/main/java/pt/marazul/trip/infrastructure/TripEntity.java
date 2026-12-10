package pt.marazul.trip.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trip_trip")
public class TripEntity {
    @Id
    private UUID id;
    @Column(name = "reservation_id", nullable = false, updatable = false)
    private UUID reservationId;
    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private UUID vehicleId;
    @Column(name = "vehicle_code", nullable = false, updatable = false)
    private String vehicleCode;
    @Column(name = "guest_id", nullable = false, updatable = false)
    private String guestId;
    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;
    @Column(name = "origin_hub_code", nullable = false, updatable = false)
    private String originHubCode;
    @Column(name = "destination_code", updatable = false)
    private String destinationCode;
    @Column(name = "return_required_pp", precision = 5, scale = 1, updatable = false)
    private BigDecimal returnRequiredPercentage;
    @Column(name = "return_warning_at")
    private Instant returnWarningAt;
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "return_warning_battery")
    private Integer returnWarningBattery;

    protected TripEntity() { }

    TripEntity(Trip trip) {
        id = trip.id();
        reservationId = trip.reservationId();
        vehicleId = trip.vehicleId();
        vehicleCode = trip.vehicleCode();
        guestId = trip.guestId();
        startedAt = trip.startedAt();
        originHubCode = trip.originHubCode();
        destinationCode = trip.destinationCode();
        returnRequiredPercentage = trip.returnRequiredPercentage();
        if (trip.hasReturnWarning()) {
            returnWarningAt = trip.returnWarning().issuedAt();
            returnWarningBattery = trip.returnWarning().batteryPercentage();
        }
    }

    Trip toDomain() {
        ReturnWarning warning = returnWarningAt == null ? null : new ReturnWarning(returnWarningAt, returnWarningBattery);
        return new Trip(id, reservationId, vehicleId, vehicleCode, guestId, startedAt, originHubCode, destinationCode,
                returnRequiredPercentage, warning);
    }
}
