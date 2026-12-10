package pt.marazul.metrics.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.metrics.application.TicketResolutionPort.TicketResolution;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class NoTicketResolutionAdapterTest {
    @Test
    void reportsNoClosedTicketsUntilTicketsCanBeClosed() {
        TicketResolution resolution = new NoTicketResolutionAdapter()
                .closedBetween(Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z"));

        assertThat(resolution).isEqualTo(new TicketResolution(0, 0));
    }
}
