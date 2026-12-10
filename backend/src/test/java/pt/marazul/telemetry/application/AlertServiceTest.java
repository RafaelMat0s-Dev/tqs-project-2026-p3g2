package pt.marazul.telemetry.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.telemetry.domain.Alert;
import pt.marazul.telemetry.domain.TelemetryReading;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlertServiceTest {
    private final Instant now = Instant.parse("2026-11-20T14:31:10Z");
    private final InMemoryAlertRepository repository = new InMemoryAlertRepository();
    private final RecordingShockEvents events = new RecordingShockEvents();
    private AlertService service;

    @BeforeEach
    void setUp() {
        service = new AlertService(repository, events, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static TelemetryReading shock(String vehicle, String hub) {
        return new TelemetryReading(vehicle, Instant.parse("2026-11-20T14:31:07Z"), 47, true, hub, true);
    }

    @Test
    void shockOpensAlertWithVehicleHubAndClockInstantAndPublishesOneEvent() {
        service.onShock(shock("B-17", "sao-bras"));

        assertThat(service.open()).singleElement().satisfies(alert -> {
            assertThat(alert.vehicleCode()).isEqualTo("B-17");
            assertThat(alert.hubId()).isEqualTo("sao-bras");
            assertThat(alert.detectedAt()).isEqualTo(now);
            assertThat(alert.isOpen()).isTrue();
            assertThat(alert.id()).isNotNull();
        });
        assertThat(events.published).hasSize(1);
        assertThat(events.published.get(0).vehicleCode()).isEqualTo("B-17");
    }

    @Test
    void threeConsecutiveShocksOfTheSameVehicleOpenOneAlertAndPublishOneEvent() {
        service.onShock(shock("B-17", "sao-bras"));
        service.onShock(shock("B-17", "sao-bras"));
        service.onShock(shock("B-17", "sao-bras"));

        assertThat(service.open()).hasSize(1);
        assertThat(events.published).hasSize(1);
    }

    @Test
    void shocksOfDifferentVehiclesOpenOneAlertEach() {
        service.onShock(shock("B-17", "sao-bras"));
        service.onShock(shock("B-18", "sao-bras"));

        assertThat(service.open()).hasSize(2);
        assertThat(events.published).hasSize(2);
    }

    @Test
    void shockAfterAcknowledgementOpensANewAlert() {
        service.onShock(shock("B-17", "sao-bras"));
        UUID first = service.open().get(0).id();
        service.acknowledge(first, "Rui");

        service.onShock(shock("B-17", "sao-bras"));

        assertThat(service.open()).singleElement().extracting(Alert::id).isNotEqualTo(first);
        assertThat(events.published).hasSize(2);
    }

    @Test
    void shockWithoutHubIsAccepted() {
        service.onShock(shock("B-17", null));

        assertThat(service.open()).singleElement().extracting(Alert::hubId).isNull();
        assertThat(events.published).hasSize(1);
    }

    @Test
    void acknowledgeRecordsWhoAndWhenAndRemovesFromOpen() {
        service.onShock(shock("B-17", "sao-bras"));
        UUID id = service.open().get(0).id();

        Alert acknowledged = service.acknowledge(id, "Rui");

        assertThat(acknowledged.acknowledgedBy()).isEqualTo("Rui");
        assertThat(acknowledged.acknowledgedAt()).isEqualTo(now);
        assertThat(service.open()).isEmpty();
    }

    @Test
    void acknowledgeUnknownAlertThrowsAlertNotFound() {
        assertThatThrownBy(() -> service.acknowledge(UUID.randomUUID(), "Rui"))
                .isInstanceOf(AlertNotFound.class);
    }

    @Test
    void secondAcknowledgementThrowsAlertAcknowledgedConflict() {
        service.onShock(shock("B-17", "sao-bras"));
        UUID id = service.open().get(0).id();
        service.acknowledge(id, "Rui");

        assertThatThrownBy(() -> service.acknowledge(id, "Marta"))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        error -> assertThat(error.rule()).isEqualTo("ALERT_ACKNOWLEDGED"));
    }

    @Test
    void openListsMostRecentFirst() {
        var older = Alert.open(UUID.randomUUID(), "B-17", "sao-bras", Instant.parse("2026-11-20T14:00:00Z"));
        var newest = Alert.open(UUID.randomUUID(), "B-18", "sao-bras", Instant.parse("2026-11-20T14:20:00Z"));
        var middle = Alert.open(UUID.randomUUID(), "B-19", "sao-bras", Instant.parse("2026-11-20T14:10:00Z"));
        repository.add(older);
        repository.add(newest);
        repository.add(middle);

        assertThat(service.open()).containsExactly(newest, middle, older);
    }
}
