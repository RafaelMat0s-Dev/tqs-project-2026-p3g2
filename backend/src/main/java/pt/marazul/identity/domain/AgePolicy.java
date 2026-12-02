package pt.marazul.identity.domain;

import java.time.LocalDate;

public record AgePolicy(int minimumAge, int adultAge) {
    public boolean hasAge(LocalDate birthDate, LocalDate on, int years) {
        return !on.isBefore(birthDate.plusYears(years));
    }

    public AgeCategory categorize(LocalDate birthDate, LocalDate on) {
        if (hasAge(birthDate, on, adultAge)) {
            return AgeCategory.ADULT;
        }
        if (hasAge(birthDate, on, minimumAge)) {
            return AgeCategory.NEEDS_AUTHORIZATION;
        }
        return AgeCategory.TOO_YOUNG;
    }
}
