package pt.marazul.network.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import pt.marazul.network.application.ConsumptionRatesPort;
import pt.marazul.network.application.InMemorySegments;
import pt.marazul.network.application.SegmentService;

class DemoNetworkSeederTest {
    private final InMemorySegments repository = new InMemorySegments();
    private final DemoNetworkSeeder seeder = new DemoNetworkSeeder(
            new SegmentService(repository, mock(ConsumptionRatesPort.class)));

    @Test
    void seedingTwiceRegistersEachSegmentOnce() {
        assertThat(seeder.seed()).isEqualTo(2);
        assertThat(seeder.seed()).isZero();
        assertThat(repository.findAll()).hasSize(2);
    }
}
