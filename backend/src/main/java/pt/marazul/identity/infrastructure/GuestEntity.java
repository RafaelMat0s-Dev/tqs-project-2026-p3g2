package pt.marazul.identity.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "identity_guest")
class GuestEntity {
    @Id
    private UUID id;
    @Column(name = "stay_id", nullable = false)
    private UUID stayId;
    @Column(nullable = false)
    private String ref;
    @Column(nullable = false)
    private String name;
    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;
    @Column(name = "code_hash", nullable = false)
    private String codeHash;
    @Column(name = "removed_at")
    private Instant removedAt;
    @Column(name = "authorized_by")
    private UUID authorizedBy;
    @Column(name = "authorized_at")
    private Instant authorizedAt;

    protected GuestEntity() { }

    GuestEntity(UUID id, UUID stayId, String ref, String name, LocalDate birthDate, String codeHash,
                Instant removedAt, UUID authorizedBy, Instant authorizedAt) {
        this.id = id;
        this.stayId = stayId;
        this.ref = ref;
        this.name = name;
        this.birthDate = birthDate;
        this.codeHash = codeHash;
        this.removedAt = removedAt;
        this.authorizedBy = authorizedBy;
        this.authorizedAt = authorizedAt;
    }

    UUID getId() { return id; }
    UUID getStayId() { return stayId; }
    String getRef() { return ref; }
    String getName() { return name; }
    LocalDate getBirthDate() { return birthDate; }
    String getCodeHash() { return codeHash; }
    Instant getRemovedAt() { return removedAt; }
    UUID getAuthorizedBy() { return authorizedBy; }
    Instant getAuthorizedAt() { return authorizedAt; }
}
