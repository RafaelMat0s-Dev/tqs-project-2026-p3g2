package pt.marazul.booking.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationTest {
    private static final Instant NOW = Instant.parse("2026-11-20T09:00:00Z");

    @ParameterizedTest(name = "janela {0} min, duração {1} min -> expira +{0}, termina +{1}")
    @CsvSource({"15, 240", "1, 30", "30, 480"})
    void immediateComputesExpiryAndEndFromTheWindowAndMaxDuration(int window, int max) {
        Reservation r = Reservation.immediate(UUID.randomUUID(), UUID.randomUUID(), "marta", NOW,
                Duration.ofMinutes(window), Duration.ofMinutes(max), 2500, 3);

        assertThat(r.startsAt()).isEqualTo(NOW);
        assertThat(r.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(window)));
        assertThat(r.endsAt()).isEqualTo(NOW.plus(Duration.ofMinutes(max)));
    }

    @Test
    void immediateStartsReservedWithDepositAndContractVersionAndNoAuthorizationYet() {
        Reservation r = Reservation.immediate(UUID.randomUUID(), UUID.randomUUID(), "marta", NOW,
                Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 3);

        assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED);
        assertThat(r.depositCents()).isEqualTo(2500);
        assertThat(r.contractVersion()).isEqualTo(3);
        assertThat(r.paymentAuthorizationId()).isNull();
        assertThat(r.withAuthorization("sim_1").paymentAuthorizationId()).isEqualTo("sim_1");
    }
}
