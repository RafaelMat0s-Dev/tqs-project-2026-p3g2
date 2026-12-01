package pt.marazul.identity.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record Guest(UUID id, UUID stayId, String ref, String name, LocalDate birthDate, String codeHash,
                    Instant removedAt, MinorAuthorization authorization) {
    public boolean isActive() {
        return removedAt == null;
    }

    public Guest withCodeHash(String newCodeHash) {
        return new Guest(id, stayId, ref, name, birthDate, newCodeHash, removedAt, authorization);
    }

    public Guest withDetails(String newName, LocalDate newBirthDate) {
        return new Guest(id, stayId, ref, newName, newBirthDate, codeHash, removedAt, authorization);
    }

    public Guest removedAt(Instant at) {
        return new Guest(id, stayId, ref, name, birthDate, codeHash, at, authorization);
    }

    public Guest reactivated() {
        return removedAt(null);
    }

    public Guest authorizedBy(UUID adultId, Instant at) {
        return new Guest(id, stayId, ref, name, birthDate, codeHash, removedAt, new MinorAuthorization(adultId, at));
    }

    public Guest withoutAuthorization() {
        return new Guest(id, stayId, ref, name, birthDate, codeHash, removedAt, null);
    }
}
