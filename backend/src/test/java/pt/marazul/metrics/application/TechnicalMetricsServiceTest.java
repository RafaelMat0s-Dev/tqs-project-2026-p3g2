package pt.marazul.metrics.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.metrics.domain.Histogram;
import pt.marazul.metrics.domain.MetricsWindow;
import pt.marazul.metrics.domain.TechnicalSummary;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TechnicalMetricsServiceTest {
    private static final Instant START = Instant.parse("2026-03-10T10:00:00Z");

    private CumulativeSnapshotSource source;
    private MutableClock clock;
    private TechnicalMetricsService service;

    @BeforeEach
    void setUp() {
        source = mock(CumulativeSnapshotSource.class);
        clock = new MutableClock(START, ZoneOffset.UTC);
        service = new TechnicalMetricsService(source, new MetricsWindow(), clock);
    }

    /** Histograma com {@code count} leituras, todas até ao limite dado (em segundos). */
    private static Histogram hist(double bound, long count) {
        return Histogram.of(Map.of(bound, count), count);
    }

    private static CumulativeSnapshot snap(long requests, long errors, Histogram latency, Histogram delay) {
        return new CumulativeSnapshot(requests, errors, latency, delay);
    }

    @Test
    void firstSampleCountsEverythingSinceStartup() {
        when(source.read()).thenReturn(snap(10, 1, hist(0.3, 10), Histogram.empty()));

        service.sample();

        TechnicalSummary s = service.current();
        assertThat(s.requests()).isEqualTo(10);
        assertThat(s.latencyP95Millis()).hasValue(300);
    }

    @Test
    void consecutiveSamplesAddOnlyTheDelta() {
        when(source.read()).thenReturn(snap(10, 1, hist(0.3, 10), Histogram.empty()));
        service.sample();
        clock.set(START.plus(Duration.ofMinutes(1)));
        when(source.read()).thenReturn(snap(25, 1, hist(0.3, 25), Histogram.empty()));

        service.sample();

        assertThat(service.current().requests()).isEqualTo(25);
    }

    @Test
    void counterDropMeansRestartAndTheCurrentSnapshotIsTheDelta() {
        when(source.read()).thenReturn(snap(100, 0, hist(0.3, 100), Histogram.empty()));
        service.sample();
        clock.set(START.plus(Duration.ofMinutes(1)));
        when(source.read()).thenReturn(snap(7, 0, hist(0.3, 7), Histogram.empty()));

        service.sample();

        assertThat(service.current().requests()).isEqualTo(107);
    }

    @Test
    void emptyDeltaAddsNoSample() {
        when(source.read()).thenReturn(CumulativeSnapshot.empty());

        service.sample();

        TechnicalSummary s = service.current();
        assertThat(s.requests()).isZero();
        assertThat(s.latencyP95Millis()).isEmpty();
        assertThat(s.serverErrorTenthsPercent()).isEmpty();
    }

    @Test
    void telemetryOnlyDeltaStillAddsASample() {
        when(source.read()).thenReturn(snap(0, 0, Histogram.empty(), hist(2.0, 4)));

        service.sample();

        assertThat(service.current().telemetryDelayP95Millis()).hasValue(2000);
    }

    @Test
    void sampleFromJustOver24HoursAgoLeavesTheWindow() {
        when(source.read()).thenReturn(snap(10, 0, hist(0.3, 10), Histogram.empty()));
        service.sample();
        clock.set(START.plus(Duration.ofHours(24)));

        assertThat(service.current().requests()).isZero();
    }

    @Test
    void sampleFrom23h59AgoStaysInTheWindow() {
        when(source.read()).thenReturn(snap(10, 0, hist(0.3, 10), Histogram.empty()));
        service.sample();
        clock.set(START.plus(Duration.ofHours(23).plusMinutes(59)));

        assertThat(service.current().requests()).isEqualTo(10);
    }

    @Test
    void scenarioC1IsWithinTheLimits() {
        when(source.read()).thenReturn(snap(200, 1, hist(0.3, 200), hist(2.0, 50)));

        service.sample();

        TechnicalSummary s = service.current();
        assertThat(s.latencyP95Millis()).hasValue(300);
        assertThat(s.serverErrorTenthsPercent()).hasValue(5);
        assertThat(s.telemetryDelayP95Millis()).hasValue(2000);
        assertThat(s.serverErrorsAboveLimit()).isFalse();
        assertThat(s.telemetryDelayAboveLimit()).isFalse();
    }

    @Test
    void scenarioC2FlagsTelemetryDelayOver5Seconds() {
        when(source.read()).thenReturn(snap(200, 1, hist(0.3, 200), hist(6.0, 50)));

        service.sample();

        assertThat(service.current().telemetryDelayAboveLimit()).isTrue();
    }
}
