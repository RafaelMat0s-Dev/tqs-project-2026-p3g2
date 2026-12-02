package pt.marazul.identity.api;

import pt.marazul.identity.application.IssuedCode;
import pt.marazul.identity.application.StayImportResult;

import java.util.List;

public record StayImportResponse(int created, int updated, int occupantsRemoved, List<CodeItem> codes) {
    public static StayImportResponse from(StayImportResult result) {
        return new StayImportResponse(result.created(), result.updated(), result.occupantsRemoved(),
                result.codes().stream().map(CodeItem::from).toList());
    }

    public record CodeItem(String externalRef, String ref, String name, String code) {
        static CodeItem from(IssuedCode issued) {
            return new CodeItem(issued.externalRef(), issued.ref(), issued.name(), issued.code());
        }
    }
}
