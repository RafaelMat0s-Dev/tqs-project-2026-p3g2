package pt.marazul.fleet.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.application.FleetService;
import pt.marazul.fleet.application.InMemoryVehicles;
import pt.marazul.fleet.domain.VehicleStatus;

class FleetMetricsTest {
    private static final Duration INTERVAL = FleetMetrics.REFRESH_INTERVAL;
    private static final String VEHICLES = "marazul.fleet.vehicles";
    private static final String LOW_BATTERY = "marazul.fleet.vehicles.low.battery";
    private static final int MINIMUM_BATTERY = 25;
    private static final Instant READING_AT = Instant.parse("2026-11-20T14:31:07Z");

    private InMemoryVehicles vehicles;
    private FleetService service;
    private SimpleMeterRegistry registry;
    private MutableClock clock;

    @BeforeEach
    void setUp() {
        vehicles = new InMemoryVehicles();
        service = new FleetService(vehicles, () -> MINIMUM_BATTERY);
        clock = new MutableClock(READING_AT, ZoneOffset.UTC);
        registry = new SimpleMeterRegistry();
        new FleetMetrics(service, clock).bindTo(registry);
    }

    @ParameterizedTest
    @EnumSource(VehicleStatus.class)
    void vehiclesGaugeCountsEachStatus(VehicleStatus status) {
        vehicles.seed("B-17", "sao-bras", status);
        vehicles.seed("B-18", "praia-da-ribeira", status);

        assertThat(registry.get(VEHICLES).tag("status", status.name()).gauge().value()).isEqualTo(2.0);
    }

    @Test
    void vehiclesGaugeIsRegisteredOnlyPerStatusWithoutHubOrVehicleTags() {
        vehicles.seed("B-17", "sao-bras", VehicleStatus.AVAILABLE);

        Set<String> statuses = registry.find(VEHICLES).meters().stream()
                .peek(meter -> assertThat(meter.getId().getTags()).hasSize(1))
                .map(Meter::getId).map(id -> id.getTag("status")).collect(Collectors.toSet());

        assertThat(statuses).containsExactlyInAnyOrderElementsOf(
                EnumSet.allOf(VehicleStatus.class).stream().map(Enum::name).toList());
    }

    @Test
    void lowBatteryGaugeCountsOnlyBelowTheContractMinimum() {
        var b24 = vehicles.seed("B-24", "sao-bras", VehicleStatus.AVAILABLE);
        var b25 = vehicles.seed("B-25", "sao-bras", VehicleStatus.AVAILABLE);
        service.applyReading(b24.code(), MINIMUM_BATTERY - 1, READING_AT);
        service.applyReading(b25.code(), MINIMUM_BATTERY, READING_AT);

        assertThat(registry.get(LOW_BATTERY).gauge().value()).isEqualTo(1.0);
    }

    @Test
    void gaugesFollowTheFleetAfterRegistration() {
        assertThat(registry.get(LOW_BATTERY).gauge().value()).isZero();

        var bike = vehicles.seed("B-30", "sao-bras", VehicleStatus.RESERVED);
        service.applyReading(bike.code(), 1, READING_AT);
        clock.set(READING_AT.plus(FleetMetrics.REFRESH_INTERVAL));

        assertThat(registry.get(LOW_BATTERY).gauge().value()).isEqualTo(1.0);
        assertThat(registry.get(VEHICLES).tag("status", "RESERVED").gauge().value()).isEqualTo(1.0);
    }

    private AtomicInteger countingQueries() {
        AtomicInteger queries = new AtomicInteger();
        InMemoryVehicles counting = new InMemoryVehicles() {
            @Override
            public java.util.Map<VehicleStatus, Long> countByStatus() {
                queries.incrementAndGet();
                return super.countByStatus();
            }

            @Override
            public long countBelowBattery(int minimum) {
                queries.incrementAndGet();
                return super.countBelowBattery(minimum);
            }
        };
        registry = new SimpleMeterRegistry();
        new FleetMetrics(new FleetService(counting, () -> MINIMUM_BATTERY), clock).bindTo(registry);
        return queries;
    }

    private void scrapeAll() {
        registry.getMeters().forEach(meter -> meter.measure().forEach(m -> m.getValue()));
    }

    @Test
    void scrapesInsideTheIntervalShareOneSnapshotOfTwoQueries() {
        AtomicInteger queries = countingQueries();

        scrapeAll();
        clock.set(READING_AT.plus(INTERVAL).minusMillis(1));
        scrapeAll();
        scrapeAll();

        assertThat(queries.get()).isEqualTo(2);
    }

    @Test
    void scrapeAfterTheIntervalQueriesAgain() {
        AtomicInteger queries = countingQueries();

        scrapeAll();
        clock.set(READING_AT.plus(INTERVAL));
        scrapeAll();

        assertThat(queries.get()).isEqualTo(4);
    }

    @Test
    void gaugesShowTheFleetAgainOnlyAfterTheInterval() {
        vehicles.seed("B-30", "sao-bras", VehicleStatus.AVAILABLE);
        assertThat(registry.get(VEHICLES).tag("status", "AVAILABLE").gauge().value()).isEqualTo(1.0);

        vehicles.seed("B-31", "sao-bras", VehicleStatus.AVAILABLE);
        assertThat(registry.get(VEHICLES).tag("status", "AVAILABLE").gauge().value()).isEqualTo(1.0);

        clock.set(READING_AT.plus(INTERVAL));
        assertThat(registry.get(VEHICLES).tag("status", "AVAILABLE").gauge().value()).isEqualTo(2.0);
    }
}
