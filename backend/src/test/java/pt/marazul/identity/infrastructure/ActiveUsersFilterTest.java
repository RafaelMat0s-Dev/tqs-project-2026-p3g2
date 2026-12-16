package pt.marazul.identity.infrastructure;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import pt.marazul.cucumber.MutableClock;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static pt.marazul.identity.infrastructure.ActiveUsersTracker.Kind.GUEST;
import static pt.marazul.identity.infrastructure.ActiveUsersTracker.Kind.STAFF;

class ActiveUsersFilterTest {
    private final ActiveUsersTracker tracker = new ActiveUsersTracker(
            new MutableClock(Instant.parse("2026-07-14T09:00:00Z"), ZoneOffset.UTC), Duration.ofMinutes(5));
    private final ActiveUsersFilter filter = new ActiveUsersFilter(tracker);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aGuestRequestCountsAsGuest() throws Exception {
        authenticate(new UsernamePasswordAuthenticationToken("guest-1", null,
                List.of(new SimpleGrantedAuthority("ROLE_GUEST"))));

        MockFilterChain chain = run();

        assertThat(tracker.active(GUEST)).isEqualTo(1);
        assertThat(tracker.active(STAFF)).isZero();
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void aStaffRequestCountsAsStaff() throws Exception {
        authenticate(new UsernamePasswordAuthenticationToken("helena@marazul.test", null,
                List.of(new SimpleGrantedAuthority("ROLE_CLIENT_MANAGER"))));

        run();

        assertThat(tracker.active(STAFF)).isEqualTo(1);
        assertThat(tracker.active(GUEST)).isZero();
    }

    @Test
    void anonymousAndUnauthenticatedRequestsAreNotCounted() throws Exception {
        authenticate(new AnonymousAuthenticationToken("key", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        run();
        SecurityContextHolder.clearContext();
        MockFilterChain chain = run();

        assertThat(tracker.active(GUEST) + tracker.active(STAFF)).isZero();
        assertThat(chain.getRequest()).isNotNull();
    }

    private static void authenticate(Authentication authentication) {
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private MockFilterChain run() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(new MockHttpServletRequest("GET", "/api/bookings"), new MockHttpServletResponse(), chain);
        return chain;
    }
}
