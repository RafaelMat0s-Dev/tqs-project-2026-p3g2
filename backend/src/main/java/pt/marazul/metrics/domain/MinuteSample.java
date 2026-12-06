package pt.marazul.metrics.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public record MinuteSample(Instant minute, long requests, long serverErrors, Histogram latency, Histogram telemetryDelay) {
    public MinuteSample {
        if (requests < 0 || serverErrors < 0 || serverErrors > requests) {
            throw new IllegalArgumentException("Contagens inválidas na amostra do minuto");
        }
        minute = minute.truncatedTo(ChronoUnit.MINUTES);
    }
}
