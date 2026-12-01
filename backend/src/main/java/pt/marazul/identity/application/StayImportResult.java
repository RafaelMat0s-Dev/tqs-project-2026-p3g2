package pt.marazul.identity.application;

import java.util.List;

public record StayImportResult(int created, int updated, int occupantsRemoved, List<IssuedCode> codes) { }
