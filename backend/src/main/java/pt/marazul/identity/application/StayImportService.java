package pt.marazul.identity.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.ImportError;
import pt.marazul.identity.domain.OccupantDraft;
import pt.marazul.identity.domain.Stay;
import pt.marazul.identity.domain.StayDraft;
import pt.marazul.identity.domain.StayImportValidator;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class StayImportService implements ImportStays {
    static final int MAX_CODE_ATTEMPTS = 5;
    private static final ZoneId ZONE = ZoneId.of("Europe/Lisbon");

    private final GuestDirectory directory;
    private final CodeGenerator generator;
    private final CodeHasher hasher;
    private final Clock clock;
    private final StayImportValidator validator = new StayImportValidator();

    public StayImportService(GuestDirectory directory, CodeGenerator generator, CodeHasher hasher, Clock clock) {
        this.directory = directory;
        this.generator = generator;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Override
    public StayImportResult importStays(List<StayDraft> drafts) {
        Instant now = clock.instant();
        List<ImportError> errors = validator.validate(drafts, LocalDate.ofInstant(now, ZONE));
        if (!errors.isEmpty()) {
            throw new InvalidStayImport(errors);
        }
        Counters counters = new Counters();
        Set<String> issuedHashes = new HashSet<>();
        for (StayDraft draft : drafts) {
            importStay(draft, now, counters, issuedHashes);
        }
        return new StayImportResult(counters.created, counters.updated, counters.removed, counters.codes);
    }

    private void importStay(StayDraft draft, Instant now, Counters counters, Set<String> issuedHashes) {
        Optional<Stay> existing = directory.findStayByExternalRef(draft.externalRef());
        Stay stay = existing
                .map(s -> new Stay(s.id(), s.externalRef(), draft.checkIn(), draft.checkOut()))
                .orElseGet(() -> new Stay(UUID.randomUUID(), draft.externalRef(), draft.checkIn(), draft.checkOut()));
        directory.save(stay);
        if (existing.isPresent()) {
            counters.updated++;
        } else {
            counters.created++;
        }
        Map<String, Guest> byRef = new HashMap<>();
        for (Guest guest : directory.findGuestsByStay(stay.id())) {
            byRef.put(guest.ref(), guest);
        }
        Set<String> inFile = new HashSet<>();
        for (OccupantDraft occupant : draft.occupants()) {
            inFile.add(occupant.ref());
            Guest current = byRef.get(occupant.ref());
            if (current == null) {
                Guest created = new Guest(UUID.randomUUID(), stay.id(), occupant.ref(), occupant.name(),
                        occupant.birthDate(), null, null, null);
                issueCode(draft, occupant, created, counters, issuedHashes);
                continue;
            }
            Guest updated = current.withDetails(occupant.name(), occupant.birthDate());
            if (!updated.isActive()) {
                updated = updated.reactivated();
            }
            if (occupant.resetCode()) {
                issueCode(draft, occupant, updated, counters, issuedHashes);
            } else {
                directory.save(updated);
            }
        }
        for (Guest guest : byRef.values()) {
            if (!inFile.contains(guest.ref()) && guest.isActive()) {
                directory.save(guest.removedAt(now));
                counters.removed++;
            }
        }
    }

    private void issueCode(StayDraft draft, OccupantDraft occupant, Guest guest, Counters counters,
                           Set<String> issuedHashes) {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = generator.codeFor(draft.externalRef(), occupant.ref());
            String hash = hasher.hash(code);
            if (issuedHashes.contains(hash) || takenByAnother(hash, guest)) {
                continue;
            }
            issuedHashes.add(hash);
            directory.save(guest.withCodeHash(hash));
            counters.codes.add(new IssuedCode(draft.externalRef(), occupant.ref(), occupant.name(), code));
            return;
        }
        throw new IllegalStateException("Não foi possível gerar um código único para o ocupante.");
    }

    private boolean takenByAnother(String hash, Guest guest) {
        return !hash.equals(guest.codeHash()) && directory.existsByCodeHash(hash);
    }

    private static final class Counters {
        int created;
        int updated;
        int removed;
        final List<IssuedCode> codes = new ArrayList<>();
    }
}
