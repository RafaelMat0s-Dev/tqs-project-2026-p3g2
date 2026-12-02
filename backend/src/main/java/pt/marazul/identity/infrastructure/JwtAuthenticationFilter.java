package pt.marazul.identity.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;

import java.io.IOException;
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final StaffAccountService accounts;

    public JwtAuthenticationFilter(JwtService jwt, StaffAccountService accounts) {
        this.jwt = jwt;
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = cookie(request, IdentityController.AUTH_COOKIE);
        if (token != null) {
            jwt.parse(token)
                    .flatMap(claims -> accounts.findActive(claims.subject()))
                    .ifPresent(account -> {
                        var authentication = new UsernamePasswordAuthenticationToken(
                                account.email(), null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + account.role())));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    });
        }
        chain.doFilter(request, response);
    }

    private static String cookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
