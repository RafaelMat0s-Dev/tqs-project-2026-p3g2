package pt.marazul.identity.domain;

import java.time.LocalDate;

public record OccupantDraft(String ref, String name, LocalDate birthDate, boolean resetCode) { }
