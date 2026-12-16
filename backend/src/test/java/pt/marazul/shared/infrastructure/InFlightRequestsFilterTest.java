package pt.marazul.shared.infrastructure;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InFlightRequestsFilterTest {
    private final InFlightRequestsFilter filter = new InFlightRequestsFilter();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    @Test
    void countsTheRequestWhileItRunsAndReleasesItAfterwards() throws Exception {
        filter.bindTo(registry);
        AtomicInteger seenInside = new AtomicInteger(-1);

        filter.doFilter(new MockHttpServletRequest("GET", "/api/locations"), new MockHttpServletResponse(),
                (request, response) -> seenInside.set((int) gauge()));

        assertThat(seenInside.get()).isEqualTo(1);
        assertThat(gauge()).isZero();
    }

    @Test
    void releasesTheRequestWhenItFails() {
        filter.bindTo(registry);

        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/api/locations"),
                new MockHttpServletResponse(), (request, response) -> {
                    throw new ServletException("falhou");
                })).isInstanceOf(ServletException.class);

        assertThat(gauge()).isZero();
    }

    @Test
    void ignoresActuatorRequests() throws Exception {
        AtomicInteger seenInside = new AtomicInteger(-1);

        filter.doFilter(new MockHttpServletRequest("GET", "/actuator/prometheus"), new MockHttpServletResponse(),
                (request, response) -> seenInside.set(filter.inFlight()));

        assertThat(seenInside.get()).isZero();
    }

    private double gauge() {
        return registry.get("marazul.http.requests.inflight").gauge().value();
    }
}
