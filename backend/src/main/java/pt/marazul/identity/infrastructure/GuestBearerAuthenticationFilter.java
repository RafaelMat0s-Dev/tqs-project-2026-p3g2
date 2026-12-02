package pt.marazul.identity.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import pt.marazul.identity.application.GuestLoginService;

import java.io.IOException;
import java.util.List;

public class GuestBearerAuthenticationFilter extends OncePerRequestFilter {
    private static final String BEARER = "Bearer ";

    private final GuestLoginService login;
    private final RequestMatcher guestEndpoints;

    public GuestBearerAuthenticationFilter(GuestLoginService login, RequestMatcher guestEndpoints) {
        this.login = login;
        this.guestEndpoints = guestEndpoints;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith(BEARER) && guestEndpoints.matches(request)) {
            login.session(authorization.substring(BEARER.length()).strip()).ifPresent(session -> {
                var authentication = new UsernamePasswordAuthenticationToken(
                        session.guestId().toString(), null, List.of(new SimpleGrantedAuthority("ROLE_GUEST")));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            });
        }
        chain.doFilter(request, response);
    }
}
