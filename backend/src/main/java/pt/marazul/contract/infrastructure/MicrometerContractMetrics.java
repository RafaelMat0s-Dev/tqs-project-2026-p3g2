package pt.marazul.contract.infrastructure;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import pt.marazul.contract.application.ContractMetrics;

@Component
class MicrometerContractMetrics implements ContractMetrics {
    private static final String PUBLICATIONS = "marazul.contract.publications";
    private static final String RESULT = "result";
    private static final String RULE = "rule";
    private static final String NO_RULE = "none";

    private final MeterRegistry registry;

    MicrometerContractMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void published() {
        count("published", NO_RULE);
    }

    @Override
    public void rejected(String rule) {
        count("rejected", rule);
    }

    private void count(String result, String rule) {
        registry.counter(PUBLICATIONS, RESULT, result, RULE, rule).increment();
    }
}
