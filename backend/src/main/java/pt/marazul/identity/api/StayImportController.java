package pt.marazul.identity.api;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.identity.application.ImportStays;
import pt.marazul.identity.domain.OccupantDraft;
import pt.marazul.identity.domain.StayDraft;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@RestController
@RequestMapping("/api/stays")
public class StayImportController {
    static final String ADMIN_KEY_HEADER = "X-Admin-Key";
    static final int MIN_KEY_BYTES = 16;

    private final ImportStays importStays;
    private final byte[] adminKey;

    public StayImportController(ImportStays importStays,
                                @Value("${marazul.identity.stays-import-key}") String adminKey) {
        this.importStays = importStays;
        this.adminKey = adminKey.getBytes(StandardCharsets.UTF_8);
        if (adminKey.isBlank() || this.adminKey.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("marazul.identity.stays-import-key tem de ter pelo menos "
                    + MIN_KEY_BYTES + " bytes.");
        }
    }

    @PostMapping
    public ResponseEntity<StayImportResponse> importStays(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String key,
            @Valid @RequestBody StayImportRequest body) {
        if (key == null || !MessageDigest.isEqual(adminKey, key.getBytes(StandardCharsets.UTF_8))) {
            throw new InvalidAdminKey();
        }
        List<StayDraft> drafts = body.stays().stream().map(StayImportController::toDraft).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(StayImportResponse.from(importStays.importStays(drafts)));
    }

    private static StayDraft toDraft(StayImportRequest.StayRequest stay) {
        return new StayDraft(stay.externalRef().strip(), stay.checkIn().toInstant(), stay.checkOut().toInstant(),
                stay.occupants().stream()
                        .map(o -> new OccupantDraft(o.ref().strip(), o.name().strip(), o.birthDate(), Boolean.TRUE.equals(o.resetCode())))
                        .toList());
    }
}
