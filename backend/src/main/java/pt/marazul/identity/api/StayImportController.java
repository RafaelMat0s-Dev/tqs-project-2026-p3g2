package pt.marazul.identity.api;

import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.identity.application.ImportStays;
import pt.marazul.identity.domain.OccupantDraft;
import pt.marazul.identity.domain.StayDraft;

import java.util.List;

@RestController
@RequestMapping("/api/stays")
public class StayImportController {
    private final ImportStays importStays;

    public StayImportController(ImportStays importStays) {
        this.importStays = importStays;
    }

    @PostMapping
    public ResponseEntity<StayImportResponse> importStays(@Valid @RequestBody StayImportRequest body) {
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
