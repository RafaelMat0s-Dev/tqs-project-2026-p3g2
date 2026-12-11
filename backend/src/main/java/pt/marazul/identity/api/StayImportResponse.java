package pt.marazul.identity.api;

import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.identity.application.IssuedCode;
import pt.marazul.identity.application.StayImportResult;

import java.util.List;

@Schema(description = "Resultado da importação")
public record StayImportResponse(@Schema(description = "Estadias criadas") int created, @Schema(description = "Estadias que já existiam e foram atualizadas") int updated, @Schema(description = "Ocupantes retirados por já não virem no pedido") int occupantsRemoved, @Schema(description = "Códigos pessoais emitidos neste pedido (só os novos ou repostos)") List<CodeItem> codes) {
    public static StayImportResponse from(StayImportResult result) {
        return new StayImportResponse(result.created(), result.updated(), result.occupantsRemoved(),
                result.codes().stream().map(CodeItem::from).toList());
    }

    public record CodeItem(@Schema(description = "Referência da estadia") String externalRef, @Schema(description = "Referência do ocupante") String ref, @Schema(description = "Nome do ocupante") String name, @Schema(description = "Código pessoal em claro; só aparece nesta resposta") String code) {
        static CodeItem from(IssuedCode issued) {
            return new CodeItem(issued.externalRef(), issued.ref(), issued.name(), issued.code());
        }
    }
}
