package pt.marazul.metrics.infrastructure;

import io.micrometer.core.instrument.MeterRegistry;
import pt.marazul.metrics.application.CumulativeSnapshot;
import pt.marazul.metrics.application.CumulativeSnapshotSource;

public class MicrometerSnapshotSource implements CumulativeSnapshotSource {
    public MicrometerSnapshotSource(MeterRegistry registry) {
    }

    @Override
    public CumulativeSnapshot read() {
        throw new UnsupportedOperationException();
    }
}
