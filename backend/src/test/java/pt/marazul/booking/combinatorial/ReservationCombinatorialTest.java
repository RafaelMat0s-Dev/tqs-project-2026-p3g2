package pt.marazul.booking.combinatorial;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.DestinationPort;
import pt.marazul.autonomy.application.Route;
import pt.marazul.autonomy.domain.EligibilityCalculator;
import pt.marazul.booking.application.BookingTermsPort.BookingTerms;
import pt.marazul.booking.application.DepositPort;
import pt.marazul.booking.application.DestinationEligibilityPort;
import pt.marazul.booking.application.GuestEligibilityPort;
import pt.marazul.booking.application.HubVehicleCatalog;
import pt.marazul.booking.application.ReservationActivationService;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.booking.application.VehicleSearchService;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.domain.VehicleSearch;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;
import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.identity.application.GuestEligibility;
import pt.marazul.identity.domain.AgePolicy;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.ReservationEligibility;
import pt.marazul.identity.domain.Stay;
import pt.marazul.identity.infrastructure.InMemoryGuestDirectory;
import pt.marazul.shared.domain.BusinessRuleViolation;
import pt.marazul.support.ContractFixtures;
import pt.marazul.support.NoOpBookingMetrics;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReservationCombinatorialTest {
    private static final String CASES = "/pict/reserva-casos.csv";
    private static final String MODEL = "/pict/reserva.pict";
    private static final String HUB = "hotel-alvina-mar";
    private static final String ROUTE_DESTINATION = "praia-da-ribeira";
    private static final String DESTINATION_WITHOUT_HUB = "miradouro-sem-hub";
    private static final int ROUTE_CONSUMPTION_TENTHS_PP = 141;
    private static final Duration CHECKOUT_GRACE = Duration.ofHours(2);
    private static final ZoneId LISBON = ZoneId.of("Europe/Lisbon");
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final String ACCEPTED = "ACCEPTED";
    private static final String PAYMENT_METHOD = "tok_visa";
    private static final ContractTerms CONTRACT = ContractFixtures.v1Terms();
    private static final AgePolicy AGE_POLICY = new AgePolicy(CONTRACT.minimumAge(), CONTRACT.adultAge());

    enum Age { UNDER_MINIMUM, AT_MINIMUM_AGE, BEFORE_ADULT_AGE, AT_ADULT_AGE }

    enum Authorization { AUTHORIZED, NOT_AUTHORIZED }

    enum ActiveReservation { YES, NO }

    enum Battery { BELOW_MINIMUM, AT_MINIMUM, BELOW_ROUTE_REQUIRED, AT_ROUTE_REQUIRED, FULL }

    enum Destination { NONE, WITH_HUB, WITHOUT_HUB }

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final VehicleRepository vehicles = new InMemoryVehicleRepository();
    private final ReservationRepository reservations = new InMemoryReservationRepository();
    private final InMemoryGuestDirectory directory = new InMemoryGuestDirectory();
    private final DepositPort deposit = mock(DepositPort.class);
    private final BookingTerms terms = new BookingTerms(CONTRACT.minimumBatteryPercentage(),
            Duration.ofMinutes(CONTRACT.pickupWindowMinutes()), Duration.ofMinutes(CONTRACT.maxDurationMinutes()),
            CONTRACT.depositCents(), 1);
    private final AutonomyService autonomy = new AutonomyService(
            (from, to) -> HUB.equals(from) && ROUTE_DESTINATION.equals(to)
                    ? Optional.of(ROUTE_CONSUMPTION_TENTHS_PP) : Optional.empty(),
            CONTRACT::autonomyMarginTenthsPp,
            code -> Optional.of(new DestinationPort.Destination(code, !DESTINATION_WITHOUT_HUB.equals(code))));
    private final DestinationEligibilityPort destinations =
            (hub, destination) -> autonomy.route(hub, destination).map(Route::requiredBatteryPercentage);
    private final GuestEligibility eligibility = new GuestEligibility(directory, () -> AGE_POLICY, CHECKOUT_GRACE);
    private final GuestEligibilityPort guests =
            (guestId, at) -> eligibility.assertCanReserve(UUID.fromString(guestId), at);
    private final ReservationService reservationService = new ReservationService(vehicles, reservations, deposit,
            guests, () -> terms, new ReservationActivationService(reservations, vehicles, new NoOpBookingMetrics()),
            new NoOpBookingMetrics(), clock);

    @ParameterizedTest(name = "idade={0}, autorização={1}, reserva ativa={2}, bateria={3}, destino={4}")
    @CsvFileSource(resources = CASES, numLinesToSkip = 1)
    void searchAndReservationFollowTheDomainRules(Age age, Authorization authorization, ActiveReservation active,
                                                  Battery battery, Destination destination) {
        when(deposit.preAuthorize(any(), anyLong(), any())).thenReturn("sim_pict");
        int percentage = percentageOf(battery);
        Vehicle vehicle = new Vehicle(UUID.randomUUID(), "B-17", HUB, "E_BIKE", percentage, Vehicle.Status.AVAILABLE);
        vehicles.save(vehicle);
        Stay stay = new Stay(UUID.randomUUID(), "estadia-pict", NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        Guest guest = guestOf(stay, age, authorization);
        directory.save(stay);
        directory.save(guest);
        if (active == ActiveReservation.YES) {
            givenActiveReservation(guest);
        }
        long activeBefore = reservations.findForGuest(guest.id().toString()).size();

        boolean offered = searchService(vehicle).search(HUB, Optional.empty(), destinationName(destination))
                .stream().anyMatch(found -> found.id().equals(vehicle.id()));
        String outcome = outcomeOf(() -> reservationService.reserveNow(vehicle.id(), guest.id().toString(), PAYMENT_METHOD));

        assertThat(offered).as("a pesquisa devolve a bicicleta").isEqualTo(expectedOffered(percentage, destination));
        assertThat(outcome).as("resultado da reserva")
                .isEqualTo(expectedOutcome(stay, guest, percentage, active == ActiveReservation.YES));
        boolean accepted = ACCEPTED.equals(outcome);
        assertThat(vehicles.findById(vehicle.id()).orElseThrow().status())
                .isEqualTo(accepted ? Vehicle.Status.RESERVED : Vehicle.Status.AVAILABLE);
        assertThat(reservations.findForGuest(guest.id().toString())).hasSize((int) activeBefore + (accepted ? 1 : 0));
        if (accepted) {
            verify(deposit, times(1)).preAuthorize(guest.id().toString(), CONTRACT.depositCents(), PAYMENT_METHOD);
        } else {
            verify(deposit, never()).preAuthorize(any(), anyLong(), any());
        }
    }

    @Test
    void theGeneratedCasesUseOnlyTheParametersAndValuesOfTheModel() throws IOException, URISyntaxException {
        Map<String, List<String>> model = parseModel();
        List<String> rows = Files.readAllLines(resource(CASES));

        assertThat(Arrays.asList(rows.get(0).split(","))).containsExactlyElementsOf(model.keySet());
        List<String> parameters = List.copyOf(model.keySet());
        for (String row : rows.subList(1, rows.size())) {
            String[] cells = row.split(",");
            assertThat(cells).hasSameSizeAs(parameters);
            for (int column = 0; column < cells.length; column++) {
                assertThat(model.get(parameters.get(column))).contains(cells[column]);
            }
        }
        assertThat(model.get("Age")).containsExactlyElementsOf(names(Age.values()));
        assertThat(model.get("Authorization")).containsExactlyElementsOf(names(Authorization.values()));
        assertThat(model.get("ActiveReservation")).containsExactlyElementsOf(names(ActiveReservation.values()));
        assertThat(model.get("Battery")).containsExactlyElementsOf(names(Battery.values()));
        assertThat(model.get("Destination")).containsExactlyElementsOf(names(Destination.values()));
    }

    private VehicleSearchService searchService(Vehicle vehicle) {
        HubVehicleCatalog catalog = hub -> List.of(new HubVehicle(vehicle.id(), vehicle.code(), vehicle.hubId(),
                vehicle.type(), vehicle.batteryPercentage(), vehicle.status()));
        return new VehicleSearchService(catalog, CONTRACT::minimumBatteryPercentage, destinations, reservations,
                () -> terms, clock);
    }

    private int percentageOf(Battery battery) {
        int routeRequired = autonomy.route(HUB, ROUTE_DESTINATION).orElseThrow().requiredBatteryPercentage();
        return switch (battery) {
            case BELOW_MINIMUM -> CONTRACT.minimumBatteryPercentage() - 1;
            case AT_MINIMUM -> CONTRACT.minimumBatteryPercentage();
            case BELOW_ROUTE_REQUIRED -> routeRequired - 1;
            case AT_ROUTE_REQUIRED -> routeRequired;
            case FULL -> 100;
        };
    }

    private Guest guestOf(Stay stay, Age age, Authorization authorization) {
        LocalDate today = NOW.atZone(LISBON).toLocalDate();
        LocalDate birthDate = switch (age) {
            case UNDER_MINIMUM -> today.minusYears(CONTRACT.minimumAge()).plusDays(1);
            case AT_MINIMUM_AGE -> today.minusYears(CONTRACT.minimumAge());
            case BEFORE_ADULT_AGE -> today.minusYears(CONTRACT.adultAge()).plusDays(1);
            case AT_ADULT_AGE -> today.minusYears(CONTRACT.adultAge());
        };
        Guest guest = new Guest(UUID.randomUUID(), stay.id(), "ocupante-pict", "Hóspede", birthDate, "hash", null, null);
        return authorization == Authorization.AUTHORIZED ? guest.authorizedBy(UUID.randomUUID(), NOW) : guest;
    }

    private void givenActiveReservation(Guest guest) {
        UUID otherVehicle = UUID.randomUUID();
        vehicles.save(new Vehicle(otherVehicle, "B-21", HUB, "E_BIKE", 100, Vehicle.Status.RESERVED));
        reservations.insert(Reservation.immediate(UUID.randomUUID(), otherVehicle, guest.id().toString(), NOW,
                terms.pickupWindow(), terms.maxDuration(), terms.depositCents(), terms.contractVersion()));
    }

    private Optional<String> destinationName(Destination destination) {
        return switch (destination) {
            case NONE -> Optional.empty();
            case WITH_HUB -> Optional.of(ROUTE_DESTINATION);
            case WITHOUT_HUB -> Optional.of(DESTINATION_WITHOUT_HUB);
        };
    }

    private boolean expectedOffered(int percentage, Destination destination) {
        boolean reservable = VehicleSearch.isReservable(Vehicle.Status.AVAILABLE, percentage,
                CONTRACT.minimumBatteryPercentage());
        boolean reachable = switch (destination) {
            case NONE -> true;
            case WITH_HUB -> EligibilityCalculator.isEligible(percentage, ROUTE_CONSUMPTION_TENTHS_PP,
                    CONTRACT.autonomyMarginTenthsPp());
            case WITHOUT_HUB -> false;
        };
        return reservable && reachable;
    }

    private String expectedOutcome(Stay stay, Guest guest, int percentage, boolean hasActiveReservation) {
        if (!VehicleSearch.isReservable(Vehicle.Status.AVAILABLE, percentage, CONTRACT.minimumBatteryPercentage())) {
            return "BR1";
        }
        String guestRule = outcomeOf(() -> {
            ReservationEligibility.check(stay, guest, AGE_POLICY, NOW, LISBON, CHECKOUT_GRACE);
            return null;
        });
        if (!ACCEPTED.equals(guestRule)) {
            return guestRule;
        }
        return hasActiveReservation ? "BR8" : ACCEPTED;
    }

    private static String outcomeOf(Supplier<?> call) {
        try {
            call.get();
            return ACCEPTED;
        } catch (BusinessRuleViolation violation) {
            return violation.rule();
        }
    }

    private static Map<String, List<String>> parseModel() throws IOException, URISyntaxException {
        Map<String, List<String>> model = new LinkedHashMap<>();
        for (String line : Files.readAllLines(resource(MODEL))) {
            int separator = line.indexOf(':');
            if (separator > 0 && !line.startsWith("IF ")) {
                model.put(line.substring(0, separator).strip(),
                        Arrays.stream(line.substring(separator + 1).split(",")).map(String::strip).toList());
            }
        }
        return model;
    }

    private static Path resource(String name) throws URISyntaxException {
        return Path.of(ReservationCombinatorialTest.class.getResource(name).toURI());
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }
}
