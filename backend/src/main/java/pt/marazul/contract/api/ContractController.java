package pt.marazul.contract.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pt.marazul.contract.application.ContractService;
import pt.marazul.contract.domain.ContractHistory;
import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.contract.domain.ContractVersion;

import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/contract")
@Tag(name = "Contrato", description = "Os valores do contrato com o hotel (preços, caução, SLA, bateria mínima, idades, consumos) em versões que nunca se alteram. Quem lê usa sempre a versão em vigor; uma reserva fica presa à versão em que foi feita (US-E2-01). Nenhum valor do contrato está fixo no código.")
@SecurityRequirement(name = "staffSession")
public class ContractController {
    private static final String STAFF_READERS = "hasAnyRole('ADMINISTRATOR', 'COORDINATOR', 'CLIENT_MANAGER')";

    private final ContractService service;

    public ContractController(ContractService service) {
        this.service = service;
    }

    @Operation(summary = "Contrato em vigor",
            description = "Devolve a versão do contrato em vigor agora: a de maior `effectiveFrom` que já passou. Todos os valores em dinheiro são inteiros em cêntimos e os instantes estão em UTC.")
    @ApiResponse(responseCode = "200", description = "Versão em vigor")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só administradora, coordenação e gestora do cliente")
    @GetMapping
    @PreAuthorize(STAFF_READERS)
    public ContractView current() {
        return ContractView.from(service.current());
    }

    @GetMapping("/versions")
    @Operation(summary = "Histórico das versões do contrato",
            description = "Lista todas as versões, da mais recente para a mais antiga. Cada uma traz quem a publicou (`author`), quando (`publishedAt`), os valores completos (`contract`) e a lista do que mudou face à versão anterior (`changes`, vazia na versão 1). Os valores em dinheiro são inteiros em cêntimos.")
    @ApiResponse(responseCode = "200", description = "Versões do contrato, da mais recente para a mais antiga")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só administradora, coordenação e gestora do cliente")
    @PreAuthorize(STAFF_READERS)
    public List<ContractVersionHistoryView> versions() {
        ContractHistory history = new ContractHistory(service.allVersions());
        return history.versions().stream()
                .sorted(Comparator.comparingInt(ContractVersion::number).reversed())
                .map(version -> ContractVersionHistoryView.from(version,
                        history.changesFor(version.number()).stream().map(ContractChangeView::from).toList()))
                .toList();
    }

    @GetMapping("/versions/{number}")
    @Operation(summary = "Obter uma versão do contrato pelo número",
            description = "As versões são numeradas a partir de 1 e nunca se alteram nem se apagam; uma reserva ou viagem guarda o número da versão com que foi feita, e é por ele que se calcula o encargo (BR10).",
            parameters = {@Parameter(name = "number", in = ParameterIn.PATH, description = "Número da versão, a partir de 1", example = "1")})
    @ApiResponse(responseCode = "200", description = "Versão pedida")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só administradora, coordenação e gestora do cliente")
    @ApiResponse(responseCode = "404", description = "Não existe essa versão")
    @PreAuthorize(STAFF_READERS)
    public ContractView version(@PathVariable int number) {
        return service.version(number).map(ContractView::from).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Não existe a versão " + number + " do contrato."));
    }

    @PutMapping
    @Operation(summary = "Publicar uma nova versão do contrato",
            description = "Cria a versão seguinte; não altera a anterior. `effectiveFrom` vazio significa «agora»; tem de ser posterior à entrada em vigor da versão anterior e nunca no passado (BR10). Cada valor tem de respeitar a sua regra: preços não negativos (BR10), caução (BR9), sobretaxa (BR11), prazos de pelo menos 1 hora (BR15), bateria mínima entre 0 e 100 % (BR1), janela de levantamento (BR6), duração máxima entre 30 e 480 minutos (BR11), idades (BR14), consumos (BR2), margem de autonomia (BR3), hora-limite e velocidade de ida e volta (BR5). Duas publicações em simultâneo dão uma só versão e um 409.")
    @ApiResponse(responseCode = "201", description = "Versão criada")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só a administradora, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "409", description = "Outra versão foi publicada entretanto (BR10); releia o contrato e tente de novo")
    @ApiResponse(responseCode = "422", description = "Um valor viola a sua regra (Problem Details com `rule` BR1 a BR15)")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public ContractView publish(@Valid @RequestBody PublishContractRequest request, Authentication authentication) {
        String author = authentication == null ? null : authentication.getName();
        return ContractView.from(service.publish(request.toTerms(), request.effectiveFrom(), author));
    }

    @PatchMapping("/usage-rules")
    @Operation(summary = "Alterar as regras de utilização do contrato",
            description = "Publica uma nova versão do contrato igual à em vigor, só com as regras de utilização alteradas: duração máxima (BR11), idade mínima e idade adulta (BR14) e, se vierem, a hora-limite e a velocidade de ida e volta (BR5). Os outros valores mantêm-se. A nova versão entra em vigor de imediato e as reservas já feitas continuam presas à versão em que nasceram (BR10).")
    @ApiResponse(responseCode = "201", description = "Nova versão criada")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só administradora e gestora do cliente, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "409", description = "Outra versão foi publicada entretanto (BR10); releia o contrato e tente de novo")
    @ApiResponse(responseCode = "422", description = "Um valor viola a sua regra (Problem Details com `rule`: BR11, BR14 ou BR5)")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRATOR', 'CLIENT_MANAGER')")
    public ContractView updateUsageRules(@Valid @RequestBody UpdateUsageRulesRequest request,
                                         Authentication authentication) {
        String author = authentication == null ? null : authentication.getName();
        return ContractView.from(service.updateUsageRules(
                request.maxDurationMinutes(), request.minimumAge(), request.adultAge(),
                request.returnDeadline(), request.roundTripSpeedKmh(), author));
    }

    @Schema(description = "Regras de utilização a alterar")
    public record UpdateUsageRulesRequest(
            @Schema(description = "Duração máxima de uma reserva, em minutos; entre 30 e 480 (BR11)") @NotNull Integer maxDurationMinutes,
            @Schema(description = "Idade mínima para reservar; abaixo desta nem com autorização (BR14)") @NotNull Integer minimumAge,
            @Schema(description = "Idade a partir da qual o hóspede é adulto e pode autorizar menores (BR14)") @NotNull Integer adultAge,
            @Schema(description = "Hora-limite (HH:mm, hora de Lisboa) a que a bicicleta tem de estar de volta quando o destino é um ponto de interesse (BR5); omitida mantém a atual") LocalTime returnDeadline,
            @Schema(description = "Velocidade média, em km/h, usada para estimar o regresso; entre 1 e 100 (BR5); omitida mantém a atual") Integer roundTripSpeedKmh) {
    }

    @Schema(description = "Valores da nova versão do contrato")
    public record PublishContractRequest(
            @Schema(description = "Instante em que a versão entra em vigor (UTC); omitido significa agora. Tem de ser posterior à versão anterior e não pode estar no passado (BR10)") Instant effectiveFrom,
            @Schema(description = "Preço fixo do desbloqueio, em cêntimos (BR10)") @NotNull Integer unlockFeeCents,
            @Schema(description = "Preço por minuto de viagem, em cêntimos; conta cada minuto iniciado (BR10)") @NotNull Integer perMinuteCents,
            @Schema(description = "Caução pré-autorizada na reserva, em cêntimos (BR9)") @NotNull Integer depositCents,
            @Schema(description = "Sobretaxa por minuto além da duração máxima e da tolerância, em cêntimos (BR11)") @NotNull Integer surchargePerMinuteCents,
            @Schema(description = "Minutos de tolerância depois da duração máxima antes de a sobretaxa começar (BR11)") @NotNull Integer surchargeToleranceMinutes,
            @Schema(description = "Limite da sobretaxa, em cêntimos (BR11)") @NotNull Integer surchargeCapCents,
            @Schema(description = "Prazo de reparação de um bilhete crítico, em horas de operação; pelo menos 1 (BR15)") @NotNull Integer slaCriticalHours,
            @Schema(description = "Prazo de reparação de um bilhete normal, em horas de operação; pelo menos 1 (BR15)") @NotNull Integer slaNormalHours,
            @Schema(description = "Prazo de reparação de um bilhete planeado, em horas de operação; pelo menos 1 (BR15)") @NotNull Integer slaPlannedHours,
            @Schema(description = "Bateria mínima, em %, para uma bicicleta ser reservável; entre 0 e 100 (BR1)") @NotNull Integer minimumBatteryPercentage,
            @Schema(description = "Minutos, a contar do início da reserva, em que se pode desbloquear; pelo menos 1 (BR6)") @NotNull Integer pickupWindowMinutes,
            @Schema(description = "Duração máxima de uma reserva, em minutos; entre 30 e 480 (BR11)") @NotNull Integer maxDurationMinutes,
            @Schema(description = "Idade mínima para reservar; abaixo desta nem com autorização (BR14)") @NotNull Integer minimumAge,
            @Schema(description = "Idade a partir da qual o hóspede é adulto e pode autorizar menores (BR14)") @NotNull Integer adultAge,
            @Schema(description = "Consumo de bateria por km, em centésimas de ponto percentual (BR2)") @NotNull Integer consumptionHundredthsPerKm,
            @Schema(description = "Consumo de bateria por metro de subida, em centésimas de ponto percentual (BR2)") @NotNull Integer consumptionHundredthsPerClimbMeter,
            @Schema(description = "Margem de segurança da autonomia, em décimas de ponto percentual: 243 = 24,3 pp; de 0 a 1000 (BR3)") @NotNull Integer autonomyMarginTenthsPp,
            @Schema(description = "Hora-limite (HH:mm, hora de Lisboa) a que a bicicleta tem de estar de volta quando o destino é um ponto de interesse (BR5)") @NotNull LocalTime returnDeadline,
            @Schema(description = "Velocidade média, em km/h, usada para estimar o regresso e compará-lo com a hora-limite; entre 1 e 100 (BR5)") @NotNull Integer roundTripSpeedKmh) {

        ContractTerms toTerms() {
            return new ContractTerms(unlockFeeCents, perMinuteCents, depositCents, surchargePerMinuteCents,
                    surchargeToleranceMinutes, surchargeCapCents, slaCriticalHours, slaNormalHours, slaPlannedHours,
                    minimumBatteryPercentage, pickupWindowMinutes, maxDurationMinutes, minimumAge, adultAge,
                    consumptionHundredthsPerKm, consumptionHundredthsPerClimbMeter, autonomyMarginTenthsPp,
                    returnDeadline, roundTripSpeedKmh);
        }
    }
}
