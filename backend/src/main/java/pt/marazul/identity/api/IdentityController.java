package pt.marazul.identity.api;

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
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public StaffResponse create(@Valid @RequestBody CreateStaffRequest request) {
        return StaffResponse.from(accounts.create(request.email(), request.displayName(), request.password(), request.role()));
    }

    @GetMapping("/staff")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public List<StaffResponse> list() {
        return accounts.list().stream().map(StaffResponse::from).toList();
    }

    @PatchMapping("/staff/{id}/deactivate")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public StaffResponse deactivate(@PathVariable UUID id, Authentication authentication) {
        return StaffResponse.from(accounts.deactivate(id, authentication.getName()));
    }

    @GetMapping("/session")
    public StaffResponse session(Authentication authentication) {
        return accounts.findActive(authentication.getName()).map(StaffResponse::from)
                .orElseThrow(StaffAccountService.InvalidCredentialsException::new);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        response.addHeader("Set-Cookie", sessionCookie("", Duration.ZERO).toString());
    }

    @PostMapping("/login")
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
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    public record CsrfResponse(String headerName, String token) { }

    public record CreateStaffRequest(
            @NotBlank @Email String email,
            @NotBlank String displayName,
            @NotBlank @Size(min = 12) String password,
            @NotNull StaffRole role) { }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }

    public record StaffResponse(UUID id, String email, String displayName, StaffRole role, boolean active) {
        static StaffResponse from(StaffAccount account) {
            return new StaffResponse(account.id(), account.email(), account.displayName(), account.role(),
                    account.active());
        }
    }
}
