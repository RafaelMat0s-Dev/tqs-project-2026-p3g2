package pt.marazul.identity.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "identity_stay")
class StayEntity {
    @Id
    private UUID id;
    @Column(name = "external_ref", nullable = false)
    private String externalRef;
    @Column(name = "check_in", nullable = false)
    private Instant checkIn;
    @Column(name = "check_out", nullable = false)
    private Instant checkOut;

    protected StayEntity() { }

    StayEntity(UUID id, String externalRef, Instant checkIn, Instant checkOut) {
        this.id = id;
        this.externalRef = externalRef;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
    }

    UUID getId() { return id; }
    String getExternalRef() { return externalRef; }
    Instant getCheckIn() { return checkIn; }
    Instant getCheckOut() { return checkOut; }
}
