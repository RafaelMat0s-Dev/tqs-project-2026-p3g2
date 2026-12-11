package pt.marazul.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.InvalidGuestCode;
import pt.marazul.identity.application.LoginResult;
import pt.marazul.identity.application.TooManyLoginAttempts;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth/guest")
@Tag(name = "Sessão do hóspede", description = "Entrada do hóspede com o código pessoal do check-in (US-E1-03). A sessão é um token que se envia em `Authorization: Bearer <token>`; dura no máximo 8 horas e nunca ultrapassa 2 horas depois do check-out (BR13).")
public class GuestAuthController {
    private static final String BEARER = "Bearer ";

    private final GuestLoginService login;

    public GuestAuthController(GuestLoginService login) {
        this.login = login;
    }

    @PostMapping
    @Operation(summary = "Entrar com o código pessoal",
            description = "Troca o código do check-in por um token de sessão. O código é validado contra o HMAC guardado, nunca em claro. Há um limite de tentativas por origem: ao excedê-lo a resposta é 429 com `Retry-After` em segundos.")
    @ApiResponse(responseCode = "200", description = "Sessão criada; guarde o `token`")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Código inválido ou fora do período de validade (BR13)")
    @ApiResponse(responseCode = "429", description = "Demasiadas tentativas; aguarde o tempo de `Retry-After`")
    public GuestLoginResponse login(@Valid @RequestBody GuestLoginRequest body, HttpServletRequest request) {
        LoginResult result = login.login(body.code(), request.getRemoteAddr());
        GuestSession session = result.session();
        return new GuestLoginResponse(result.token(), session.guestId(), session.name(), session.expiresAt());
    }

    @GetMapping("/session")
    @Operation(summary = "Ver a sessão do hóspede",
            description = "Confirma que o token ainda vale e devolve quem é e quando expira. Serve para a interface decidir se pede o código outra vez.")
    @ApiResponse(responseCode = "200", description = "Sessão válida")
    @ApiResponse(responseCode = "401", description = "Token em falta, inválido ou expirado")
    @SecurityRequirement(name = "guestBearer")
    public ResponseEntity<?> session(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                     HttpServletRequest request) {
        if (authorization != null && authorization.startsWith(BEARER)) {
            var session = login.session(authorization.substring(BEARER.length()).strip());
            if (session.isPresent()) {
                GuestSession found = session.get();
                return ResponseEntity.ok(new GuestSessionResponse(found.guestId(), found.name(), found.expiresAt()));
            }
        }
        ProblemDetail problem = problem(HttpStatus.UNAUTHORIZED, "Sessão inválida ou expirada",
                "A sessão não é válida ou já expirou.", request);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    @ExceptionHandler(InvalidGuestCode.class)
    ProblemDetail invalidCode(InvalidGuestCode exception, HttpServletRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, "Código inválido", exception.getMessage(), request);
    }

    @ExceptionHandler(TooManyLoginAttempts.class)
    ResponseEntity<ProblemDetail> tooManyAttempts(TooManyLoginAttempts exception, HttpServletRequest request) {
        Duration wait = exception.retryAfter();
        long seconds = wait.toSeconds() + (wait.toNanosPart() > 0 ? 1 : 0);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, "Demasiadas tentativas", exception.getMessage(), request));
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @Schema(description = "Pedido de entrada do hóspede")
    public record GuestLoginRequest(@Schema(description = "Código pessoal do check-in, por exemplo MARTA-2026 na demonstração") @NotBlank String code) { }

    @Schema(description = "Sessão criada")
    public record GuestLoginResponse(@Schema(description = "Token a enviar em `Authorization: Bearer`") String token, @Schema(description = "Identificador do hóspede") UUID guestId, @Schema(description = "Nome do hóspede") String name, @Schema(description = "Instante em que a sessão deixa de valer (UTC)") Instant expiresAt) { }

    @Schema(description = "Sessão do hóspede")
    public record GuestSessionResponse(@Schema(description = "Identificador do hóspede") UUID guestId, @Schema(description = "Nome do hóspede") String name, @Schema(description = "Instante em que a sessão deixa de valer (UTC)") Instant expiresAt) { }
}
