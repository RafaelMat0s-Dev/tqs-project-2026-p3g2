package pt.marazul.booking.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.support.ReservationFixtures;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VehicleSearchServiceTest {
    private static final String HUB = "hotel-alvina-mar";
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    private final HubVehicleCatalog catalog = mock(HubVehicleCatalog.class);
    private final MinimumBatteryPort minimumBattery = mock(MinimumBatteryPort.class);
    private final ReservationRepository reservations = new InMemoryReservationRepository();
    private final BookingTermsPort terms = () -> new BookingTermsPort.BookingTerms(25, Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final VehicleSearchService service = new VehicleSearchService(catalog, minimumBattery, reservations, terms, clock);

    private static HubVehicle bike(String code, int battery) {
        return new HubVehicle(UUID.randomUUID(), code, HUB, "E_BIKE", battery, Vehicle.Status.AVAILABLE);
    }

    @ParameterizedTest(name = "contrato com mínimo {0} %: {1} bicicleta(s) entre 24 %, 25 % e 30 %")
    @CsvSource({"25, 2", "26, 1", "30, 1", "31, 0"})
    void theMinimumComesFromTheContractPort(int minimum, int expected) {
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike("B-01", 24), bike("B-02", 25), bike("B-03", 30)));
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(minimum);

        assertThat(service.search(HUB, Optional.empty())).hasSize(expected);
    }

    @Test
    void theCatalogIsAskedForTheRequestedHub() {
        when(catalog.availableAt("sao-bras")).thenReturn(List.of());
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);

        assertThat(service.search("sao-bras", Optional.of("E_BIKE"))).isEmpty();
        verify(catalog).availableAt("sao-bras");
    }

    @ParameterizedTest(name = "reserva de outro hóspede a começar {0} min depois de agora: bicicleta excluída = {1}")
    @CsvSource({"239, true", "240, false", "-239, true", "-240, false"})
    void aReservationOverlappingTheNextMaximumDurationExcludesTheVehicle(long startOffsetMinutes, boolean excluded) {
        HubVehicle busy = bike("B-17", 80);
        when(catalog.availableAt(HUB)).thenReturn(List.of(busy, bike("B-02", 80)));
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);
        Instant start = NOW.plus(Duration.ofMinutes(startOffsetMinutes));
        ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), busy.id(), "marta", start, Duration.ofMinutes(15),
                Duration.ofMinutes(240), 2500, 1));

        assertThat(service.search(HUB, Optional.empty()).stream().map(HubVehicle::code).toList())
                .contains("B-02")
                .matches(codes -> codes.contains("B-17") != excluded);
    }

    @Test
    void aCancelledReservationDoesNotExcludeTheVehicle() {
        HubVehicle bike = bike("B-17", 80);
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike));
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);
        ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), bike.id(), "marta", NOW.plus(Duration.ofHours(1)),
                Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1).withStatus(Reservation.Status.CANCELLED));

        assertThat(service.search(HUB, Optional.empty())).hasSize(1);
    }
}
