package pt.marazul.identity.application;

import pt.marazul.identity.domain.StayDraft;

import java.util.List;

public interface ImportStays {
    StayImportResult importStays(List<StayDraft> drafts);
}
