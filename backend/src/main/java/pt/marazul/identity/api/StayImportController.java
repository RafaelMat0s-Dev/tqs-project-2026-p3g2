package pt.marazul.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Importação de estadias", description = "Carga das estadias e dos ocupantes vindos do sistema do hotel (US-E1-02). Só a administradora. A resposta traz os códigos pessoais em claro uma única vez; não são guardados em claro.")
@SecurityRequirement(name = "staffSession")
public class StayImportController {
    private final ImportStays importStays;

    public StayImportController(ImportStays importStays) {
        this.importStays = importStays;
    }

    @PostMapping
    @Operation(summary = "Importar ou atualizar estadias e ocupantes",
            description = "Cria as estadias novas e atualiza as que já existem (pelo `externalRef`), até 500 por pedido e 20 ocupantes por estadia. Cada ocupante novo recebe um código pessoal; um ocupante existente só recebe outro se `resetCode=true`. Os ocupantes que deixaram de vir no pedido são removidos da estadia (`occupantsRemoved`). O código do hóspede vale do check-in até 2 horas depois do check-out (BR13) e um menor só reserva com a autorização de um adulto da estadia (BR14). A resposta leva `Cache-Control: no-store` porque contém códigos.")
    @ApiResponse(responseCode = "200", description = "Contagens e códigos emitidos (guarde-os; não voltam a ser mostrados)")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só a administradora pode importar estadias, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "422", description = "Regra violada (Problem Details com `rule`)")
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
