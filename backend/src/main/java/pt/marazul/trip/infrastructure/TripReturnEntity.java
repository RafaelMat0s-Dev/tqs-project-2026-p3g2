package pt.marazul.trip.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pt.marazul.trip.domain.TripCharge;
import pt.marazul.trip.domain.TripReturn;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trip_return")
public class TripReturnEntity {
    @Id
    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "hub_code", nullable = false, updatable = false)
    private String hubCode;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "ended_at", nullable = false, updatable = false)
    private Instant endedAt;

    @Column(name = "contract_version", nullable = false, updatable = false)
    private int contractVersion;

    @Column(name = "charged_minutes", nullable = false, updatable = false)
    private long chargedMinutes;

    @Column(name = "unlock_fee_cents", nullable = false, updatable = false)
    private long unlockFeeCents;

    @Column(name = "time_cents", nullable = false, updatable = false)
    private long timeCents;

    @Column(name = "surcharge_minutes", nullable = false, updatable = false)
    private long surchargeMinutes;

    @Column(name = "surcharge_cents", nullable = false, updatable = false)
    private long surchargeCents;

    @Column(name = "charge_cents", nullable = false, updatable = false)
    private long chargeCents;

    protected TripReturnEntity() { }

    TripReturnEntity(TripReturn tripReturn) {
        tripId = tripReturn.tripId();
        hubCode = tripReturn.hubCode();
        startedAt = tripReturn.startedAt();
        endedAt = tripReturn.endedAt();
        contractVersion = tripReturn.contractVersion();
        chargedMinutes = tripReturn.charge().chargedMinutes();
        unlockFeeCents = tripReturn.charge().unlockFeeCents();
        timeCents = tripReturn.charge().timeCents();
        surchargeMinutes = tripReturn.charge().surchargeMinutes();
        surchargeCents = tripReturn.charge().surchargeCents();
        chargeCents = tripReturn.chargeCents();
    }

    TripReturn toDomain() {
        return new TripReturn(tripId, hubCode, startedAt, endedAt, contractVersion,
                new TripCharge(chargedMinutes, unlockFeeCents, timeCents, surchargeMinutes, surchargeCents));
    }
}
