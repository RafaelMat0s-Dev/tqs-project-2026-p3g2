package pt.marazul.identity.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class ActiveUsersFilter extends OncePerRequestFilter {
    private static final String GUEST_AUTHORITY = "ROLE_GUEST";

    private final ActiveUsersTracker tracker;

    public ActiveUsersFilter(ActiveUsersTracker tracker) {
        this.tracker = tracker;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            boolean guest = authentication.getAuthorities().stream()
                    .anyMatch(authority -> GUEST_AUTHORITY.equals(authority.getAuthority()));
            tracker.seen(guest ? ActiveUsersTracker.Kind.GUEST : ActiveUsersTracker.Kind.STAFF,
                    authentication.getName());
        }
        chain.doFilter(request, response);
    }
}
