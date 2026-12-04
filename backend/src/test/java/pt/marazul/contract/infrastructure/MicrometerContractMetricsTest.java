package pt.marazul.contract.infrastructure;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class MicrometerContractMetricsTest {
    private static final String METER = "marazul.contract.publications";

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerContractMetrics metrics = new MicrometerContractMetrics(registry);

    @Test
    void aPublishedVersionCountsWithoutARule() {
        metrics.published();
        metrics.published();

        assertThat(registry.get(METER).tag("result", "published").tag("rule", "none").counter().count())
                .isEqualTo(2.0);
    }

    @ParameterizedTest(name = "uma publicação recusada pela regra {0} conta separadamente")
    @ValueSource(strings = {"BR1", "BR9", "BR10", "BR11", "BR14", "BR15"})
    void aRejectedPublicationCountsPerRule(String rule) {
        metrics.rejected(rule);

        assertThat(registry.get(METER).tag("result", "rejected").tag("rule", rule).counter().count())
                .isEqualTo(1.0);
        assertThat(registry.find(METER).tag("result", "published").counter()).isNull();
    }
}
