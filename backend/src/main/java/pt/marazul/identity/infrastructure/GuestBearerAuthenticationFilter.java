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
    private final RequestMatcher guestOnlyEndpoints;

    public GuestBearerAuthenticationFilter(GuestLoginService login, RequestMatcher guestEndpoints,
                                           RequestMatcher guestOnlyEndpoints) {
        this.login = login;
        this.guestEndpoints = guestEndpoints;
        this.guestOnlyEndpoints = guestOnlyEndpoints;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith(BEARER) && guestEndpoints.matches(request)) {
            var session = login.session(authorization.substring(BEARER.length()).strip());
            if (session.isPresent()) {
                var authentication = new UsernamePasswordAuthenticationToken(
                        session.get().guestId().toString(), null, List.of(new SimpleGrantedAuthority("ROLE_GUEST")));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else if (guestOnlyEndpoints.matches(request)) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
