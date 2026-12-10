package pt.marazul.telemetry.domain;

import org.junit.jupiter.api.Test;
import pt.marazul.shared.domain.BusinessRuleConflict;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlertTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000017");
    private static final Instant DETECTED = Instant.parse("2026-11-20T14:31:07Z");
    private static final Instant ACKNOWLEDGED = Instant.parse("2026-11-20T14:35:00Z");

    private static Alert open() {
        return Alert.open(ID, "B-17", "sao-bras", DETECTED);
    }

    @Test
    void openedAlertIsOpenWithoutAuthor() {
        var alert = open();

        assertThat(alert.isOpen()).isTrue();
        assertThat(alert.acknowledgedBy()).isNull();
        assertThat(alert.acknowledgedAt()).isNull();
        assertThat(alert.vehicleCode()).isEqualTo("B-17");
        assertThat(alert.hubId()).isEqualTo("sao-bras");
        assertThat(alert.detectedAt()).isEqualTo(DETECTED);
    }

    @Test
    void acknowledgingRecordsAuthorAndInstantAndCloses() {
        var acknowledged = open().acknowledge("Rui", ACKNOWLEDGED);

        assertThat(acknowledged.isOpen()).isFalse();
        assertThat(acknowledged.acknowledgedBy()).isEqualTo("Rui");
        assertThat(acknowledged.acknowledgedAt()).isEqualTo(ACKNOWLEDGED);
        assertThat(acknowledged.id()).isEqualTo(ID);
    }

    @Test
    void secondAcknowledgementIsRejectedAndKeepsTheFirst() {
        var acknowledged = open().acknowledge("Rui", ACKNOWLEDGED);

        assertThatThrownBy(() -> acknowledged.acknowledge("Duarte", ACKNOWLEDGED.plusSeconds(60)))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        error -> assertThat(error.rule()).isEqualTo("ALERT_ACKNOWLEDGED"));
        assertThat(acknowledged.acknowledgedBy()).isEqualTo("Rui");
        assertThat(acknowledged.acknowledgedAt()).isEqualTo(ACKNOWLEDGED);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsMissingOrBlankAuthor(String by) {
        var alert = open();

        assertThatThrownBy(() -> alert.acknowledge(by, ACKNOWLEDGED))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(alert.isOpen()).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsMissingOrBlankVehicleCode(String code) {
        assertThatThrownBy(() -> Alert.open(ID, code, "sao-bras", DETECTED))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingDetectionInstant() {
        assertThatThrownBy(() -> Alert.open(ID, "B-17", "sao-bras", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsMissingHubId() {
        var alert = Alert.open(ID, "B-17", null, DETECTED);

        assertThat(alert.hubId()).isNull();
        assertThat(alert.isOpen()).isTrue();
    }
}
