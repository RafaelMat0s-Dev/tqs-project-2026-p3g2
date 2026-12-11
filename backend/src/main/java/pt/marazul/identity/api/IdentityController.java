package pt.marazul.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Sessão e contas da equipa", description = "Entrada da equipa e gestão das contas (US-E1-01). A sessão é um cookie `marazul_session` (HttpOnly, SameSite=Strict) e todos os pedidos que alteram dados levam o cabeçalho CSRF devolvido por GET /api/auth/csrf. Papéis: ADMINISTRATOR, COORDINATOR, TECHNICIAN e CLIENT_MANAGER.")
public class IdentityController {
    public static final String AUTH_COOKIE = "marazul_session";

    private final StaffAccountService accounts;
    private final JwtService jwt;
    private final boolean cookieSecure;

    public IdentityController(StaffAccountService accounts, JwtService jwt,
                              @Value("${marazul.security.cookie-secure:true}") boolean cookieSecure) {
        this.accounts = accounts;
        this.jwt = jwt;
        this.cookieSecure = cookieSecure;
    }

    @PostMapping("/staff")
    @Operation(summary = "Criar uma conta da equipa",
            description = "A palavra-passe tem pelo menos 12 caracteres e guarda-se com Argon2; nunca é devolvida. O email é único.")
    @ApiResponse(responseCode = "201", description = "Conta criada")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só a administradora, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "409", description = "Já existe uma conta com este email")
    @SecurityRequirement(name = "staffSession")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public StaffResponse create(@Valid @RequestBody CreateStaffRequest request) {
        return StaffResponse.from(accounts.create(request.email(), request.displayName(), request.password(), request.role()));
    }

    @GetMapping("/staff")
    @Operation(summary = "Listar as contas da equipa",
            description = "Devolve todas as contas, ativas e desativadas.")
    @ApiResponse(responseCode = "200", description = "Contas da equipa")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só a administradora")
    @SecurityRequirement(name = "staffSession")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public List<StaffResponse> list() {
        return accounts.list().stream().map(StaffResponse::from).toList();
    }

    @PatchMapping("/staff/{id}/deactivate")
    @Operation(summary = "Desativar uma conta da equipa",
            description = "A conta deixa de poder entrar e as sessões em curso deixam de valer. Não se pode desativar a própria conta.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da conta", example = "5b1d2e7f-8a3c-4f60-9d12-6e0a4b3c8d77")})
    @ApiResponse(responseCode = "200", description = "Conta desativada")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só a administradora, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "400", description = "Não pode desativar a sua própria conta")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada")
    @SecurityRequirement(name = "staffSession")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public StaffResponse deactivate(@PathVariable UUID id, Authentication authentication) {
        return StaffResponse.from(accounts.deactivate(id, authentication.getName()));
    }

    @GetMapping("/session")
    @Operation(summary = "Ver a sessão da equipa",
            description = "Devolve a conta autenticada pelo cookie. A interface chama-o ao carregar para saber se há sessão.")
    @ApiResponse(responseCode = "200", description = "Conta da sessão")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @SecurityRequirement(name = "staffSession")
    public StaffResponse session(Authentication authentication) {
        return accounts.findActive(authentication.getName()).map(StaffResponse::from)
                .orElseThrow(StaffAccountService.InvalidCredentialsException::new);
    }

    @PostMapping("/logout")
    @Operation(summary = "Terminar a sessão da equipa",
            description = "Apaga o cookie da sessão. Não precisa de sessão e pode ser chamado mais de uma vez.")
    @ApiResponse(responseCode = "204", description = "Cookie apagado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        response.addHeader("Set-Cookie", sessionCookie("", Duration.ZERO).toString());
    }

    @PostMapping("/login")
    @Operation(summary = "Entrar na área reservada",
            description = "Verifica o email e a palavra-passe e põe o cookie `marazul_session` (8 horas). A resposta é igual para email desconhecido e palavra-passe errada, para não revelar quais contas existem.")
    @ApiResponse(responseCode = "200", description = "Sessão criada; o cookie vem no `Set-Cookie`")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Email ou palavra-passe inválidos, ou conta desativada")
    public StaffResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        StaffAccount account = accounts.authenticate(request.email(), request.password());
        response.addHeader("Set-Cookie", sessionCookie(jwt.issue(account), Duration.ofHours(8)).toString());
        return StaffResponse.from(account);
    }

    private ResponseCookie sessionCookie(String value, Duration maxAge) {
        return ResponseCookie.from(AUTH_COOKIE, value)
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(maxAge).build();
    }

    @GetMapping("/csrf")
    @Operation(summary = "Obter o token CSRF",
            description = "Devolve o nome do cabeçalho (`headerName`) e o valor (`token`) a enviar em todos os pedidos POST, PUT, PATCH e DELETE, da equipa e do hóspede. O mesmo valor fica no cookie `XSRF-TOKEN`.")
    @ApiResponse(responseCode = "200", description = "Cabeçalho e token CSRF")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @Schema(description = "Token CSRF")
    public record CsrfResponse(@Schema(description = "Nome do cabeçalho em que o token se envia (X-XSRF-TOKEN)") String headerName, @Schema(description = "Valor do token") String token) { }

    @Schema(description = "Pedido para criar uma conta da equipa")
    public record CreateStaffRequest(
            @Schema(description = "Email profissional; único e usado para entrar") @NotBlank @Email String email,
            @Schema(description = "Nome para mostrar na interface") @NotBlank String displayName,
            @Schema(description = "Palavra-passe inicial, com pelo menos 12 caracteres") @NotBlank @Size(min = 12) String password,
            @Schema(description = "Papel da conta: ADMINISTRATOR, COORDINATOR, TECHNICIAN ou CLIENT_MANAGER") @NotNull StaffRole role) { }

    @Schema(description = "Pedido de entrada da equipa")
    public record LoginRequest(@Schema(description = "Email da conta") @NotBlank @Email String email, @Schema(description = "Palavra-passe da conta") @NotBlank String password) { }

    @Schema(description = "Conta da equipa")
    public record StaffResponse(@Schema(description = "Identificador da conta") UUID id, @Schema(description = "Email da conta") String email, @Schema(description = "Nome para mostrar") String displayName, @Schema(description = "Papel da conta") StaffRole role, @Schema(description = "`false` se a conta foi desativada") boolean active) {
        static StaffResponse from(StaffAccount account) {
            return new StaffResponse(account.id(), account.email(), account.displayName(), account.role(),
                    account.active());
        }
    }
}
