package pt.marazul.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestNotFound;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.MinorAuthorizationService;
import pt.marazul.identity.application.StayOccupants;
import pt.marazul.identity.application.StayOccupantsQuery;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/guests")
@Tag(name = "Estadia e autorizações", description = "A estadia do hóspede e a autorização de menores por um adulto da mesma estadia (US-E1-02, BR14). Estes endpoints validam o token do hóspede eles próprios e devolvem 401 sem ele.")
@SecurityRequirement(name = "guestBearer")
public class GuestController {
    private static final String BEARER = "Bearer ";

    private final GuestLoginService login;
    private final StayOccupantsQuery occupants;
    private final MinorAuthorizationService authorizations;

    public GuestController(GuestLoginService login, StayOccupantsQuery occupants,
                           MinorAuthorizationService authorizations) {
        this.login = login;
        this.occupants = occupants;
        this.authorizations = authorizations;
    }

    @GetMapping("/me/stay")
    @Operation(summary = "Ver a minha estadia e os ocupantes",
            description = "Devolve quem é o hóspede autenticado e todos os ocupantes da estadia. Para cada ocupante diz se é menor, se pode ser autorizado, se é novo demais para reservar e se já está autorizado.")
    @ApiResponse(responseCode = "200", description = "Estadia e ocupantes")
    @ApiResponse(responseCode = "401", description = "Sessão de hóspede em falta ou expirada")
    public StayResponse myStay(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        GuestSession session = authenticate(authorization);
        try {
            return StayResponse.from(occupants.forGuest(session.guestId()));
        } catch (GuestNotFound e) {
            throw new Unauthenticated();
        }
    }

    @PostMapping("/{minorId}/authorization")
    @Operation(summary = "Autorizar um menor a reservar",
            description = "Só um adulto da mesma estadia autoriza, e só um menor com a idade mínima do contrato (BR14).",
            parameters = {@Parameter(name = "minorId", in = ParameterIn.PATH, description = "Identificador do ocupante menor", example = "9c4b7a0e-2f1d-4c6a-8f3b-5d1e0a9b7c21")})
    @ApiResponse(responseCode = "200", description = "Ocupante com a autorização dada")
    @ApiResponse(responseCode = "401", description = "Sessão de hóspede em falta ou expirada")
    @ApiResponse(responseCode = "404", description = "Ocupante não encontrado nesta estadia")
    @ApiResponse(responseCode = "422", description = "Quem autoriza não é adulto, ou o menor é novo demais (BR14)")
    public OccupantResponse authorize(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID minorId) {
        GuestSession session = authenticate(authorization);
        requireCaller(session);
        authorizations.authorize(session.guestId(), minorId);
        return occupants.forGuest(session.guestId()).occupants().stream()
                .filter(o -> o.id().equals(minorId)).findFirst().map(OccupantResponse::from)
                .orElseThrow(GuestNotFound::new);
    }

    @DeleteMapping("/{minorId}/authorization")
    @Operation(summary = "Retirar a autorização a um menor",
            description = "O menor deixa de poder reservar.",
            parameters = {@Parameter(name = "minorId", in = ParameterIn.PATH, description = "Identificador do ocupante menor", example = "9c4b7a0e-2f1d-4c6a-8f3b-5d1e0a9b7c21")})
    @ApiResponse(responseCode = "204", description = "Autorização retirada")
    @ApiResponse(responseCode = "401", description = "Sessão de hóspede em falta ou expirada")
    @ApiResponse(responseCode = "404", description = "Ocupante não encontrado nesta estadia")
    public ResponseEntity<Void> revoke(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID minorId) {
        GuestSession session = authenticate(authorization);
        requireCaller(session);
        authorizations.revoke(session.guestId(), minorId);
        return ResponseEntity.noContent().build();
    }

    private void requireCaller(GuestSession session) {
        try {
            occupants.forGuest(session.guestId());
        } catch (GuestNotFound e) {
            throw new Unauthenticated();
        }
    }

    private GuestSession authenticate(String authorization) {
        if (authorization != null && authorization.startsWith(BEARER)) {
            return login.session(authorization.substring(BEARER.length()).strip()).orElseThrow(Unauthenticated::new);
        }
        throw new Unauthenticated();
    }

    @ExceptionHandler(Unauthenticated.class)
    ProblemDetail unauthenticated(HttpServletRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, "Sessão inválida ou expirada",
                "A sessão não é válida ou já expirou.", request);
    }

    @ExceptionHandler(GuestNotFound.class)
    ProblemDetail notFound(GuestNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Hóspede não encontrado", exception.getMessage(), request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    static class Unauthenticated extends RuntimeException { }

    @Schema(description = "Ocupante de uma estadia")
    public record OccupantResponse(@Schema(description = "Identificador do ocupante") UUID id, @Schema(description = "Nome do ocupante") String name, @Schema(description = "`true` se é menor de idade") boolean minor, @Schema(description = "`true` se um adulto o pode autorizar (menor com idade mínima do contrato)") boolean canBeAuthorized, @Schema(description = "`true` se está abaixo da idade mínima para reservar, nem com autorização (BR14)") boolean tooYoung,
                                   @Schema(description = "`true` se já tem autorização de um adulto da estadia") boolean authorized) {
        static OccupantResponse from(StayOccupants.Occupant o) {
            return new OccupantResponse(o.id(), o.name(), o.minor(), o.canBeAuthorized(), o.tooYoung(), o.authorized());
        }
    }

    public record MeResponse(@Schema(description = "Identificador do hóspede autenticado") UUID id, @Schema(description = "`true` se o hóspede é adulto e por isso pode autorizar menores") boolean adult) { }

    @Schema(description = "A estadia do hóspede")
    public record StayResponse(@Schema(description = "O hóspede autenticado") MeResponse me, @Schema(description = "Todos os ocupantes da estadia, incluindo o próprio") List<OccupantResponse> occupants) {
        static StayResponse from(StayOccupants stay) {
            return new StayResponse(new MeResponse(stay.me().id(), stay.me().adult()),
                    stay.occupants().stream().map(OccupantResponse::from).toList());
        }
    }
}
