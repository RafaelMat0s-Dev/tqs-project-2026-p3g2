package pt.marazul.identity.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StayImportValidator {
    public List<ImportError> validate(List<StayDraft> drafts, LocalDate today) {
        List<ImportError> errors = new ArrayList<>();
        if (drafts.isEmpty()) {
            errors.add(new ImportError(null, null, "stays", "O ficheiro não tem estadias."));
            return errors;
        }
        Set<String> seenStays = new HashSet<>();
        for (int i = 0; i < drafts.size(); i++) {
            validateStay(i, drafts.get(i), today, seenStays, errors);
        }
        return errors;
    }

    private void validateStay(int index, StayDraft stay, LocalDate today, Set<String> seenStays,
                              List<ImportError> errors) {
        String ref = stay.externalRef();
        if (!seenStays.add(ref)) {
            errors.add(new ImportError(index, ref, "externalRef", "A referência da estadia está repetida no ficheiro."));
        }
        if (stay.checkOut().isBefore(stay.checkIn())) {
            errors.add(new ImportError(index, ref, "checkOut", "O check-out é anterior ao check-in."));
        }
        if (stay.occupants().isEmpty()) {
            errors.add(new ImportError(index, ref, "occupants", "A estadia não tem ocupantes."));
        }
        Set<String> seenOccupants = new HashSet<>();
        for (OccupantDraft occupant : stay.occupants()) {
            if (!seenOccupants.add(occupant.ref())) {
                errors.add(new ImportError(index, ref, "occupants",
                        "A referência do ocupante «" + occupant.ref() + "» está repetida na estadia."));
            }
            if (occupant.birthDate().isAfter(today)) {
                errors.add(new ImportError(index, ref, "birthDate",
                        "A data de nascimento de «" + occupant.ref() + "» está no futuro."));
            }
        }
    }
}
