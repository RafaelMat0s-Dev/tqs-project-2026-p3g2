package pt.marazul.trip.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.trip.application.ReturnableTripPort.ReturnableTrip;
import pt.marazul.trip.domain.Fare;
import pt.marazul.trip.domain.FareFixtures;
import pt.marazul.trip.domain.Surcharge;
import pt.marazul.trip.domain.ReturnPolicy;
import pt.marazul.trip.domain.TripReturn;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReturnServiceTest {
    private static final Instant STARTED = Instant.parse("2026-12-07T10:00:00Z");
    private static final String HOTEL = "hotel-alvina-mar";
    private static final String PRAIA = "praia-da-ribeira";
    private static final ReturnPolicy POLICY = new ReturnPolicy(1000, "operacoes@marazul.test");

    private final UUID tripId = UUID.randomUUID();
    private final UUID vehicleId = UUID.randomUUID();
    private final FakeTrips trips = new FakeTrips();
    private final FakeReturns returns = new FakeReturns();
    private final FakeHubs hubs = new FakeHubs();
    private final FakeVehicles vehicles = new FakeVehicles();
    private final FakeEvents events = new FakeEvents();
    private final FakeReservationPort reservations = new FakeReservationPort();
    private final Map<Integer, Fare> faresByVersion = new HashMap<>(Map.of(1, FareFixtures.CONTRACT_V1));
    private UUID reservationId;

    @BeforeEach
    void martaIsOnATrip() {
        martaReservedUnderContractVersion(1);
        hubs.add(new ReturnHubPort.ReturnHub(HOTEL, "Hotel Alvina Mar", true, 9));
    }

    private void martaReservedUnderContractVersion(int version) {
        reservationId = reservations.add("marta", STARTED, ReservationSnapshot.State.CONVERTED, version);
        trips.byId.put(tripId, new ReturnableTripPort.ReturnableTrip(tripId, reservationId, "marta", vehicleId, STARTED));
    }

    private ReturnService serviceAt(Duration afterStart) {
        return new ReturnService(trips, returns, reservations, hubs, faresByVersion::get, vehicles, events, POLICY,
                Clock.fixed(STARTED.plus(afterStart), ZoneId.of("Europe/Lisbon")));
    }

    private void nothingChanged() {
        assertThat(returns.saved).isEmpty();
        assertThat(vehicles.parked).isEmpty();
        assertThat(vehicles.endedInPlace).isEmpty();
        assertThat(events.ended).isEmpty();
        assertThat(reservations.completed).isEmpty();
    }

    @Test
    void martaReturnsAtHotelAlvinaMarAfter30MinutesAndPays250Cents() {
        TripReturn tripReturn = serviceAt(Duration.ofMinutes(30)).returnTrip(tripId, "marta", HOTEL);

        assertThat(tripReturn.tripId()).isEqualTo(tripId);
        assertThat(tripReturn.hubCode()).isEqualTo(HOTEL);
        assertThat(tripReturn.endedAt()).isEqualTo(STARTED.plus(Duration.ofMinutes(30)));
        assertThat(tripReturn.chargeCents()).isEqualTo(250);
        assertThat(returns.saved).containsExactly(tripReturn);
    }

    @Test
    void theBikeIsParkedAvailableAtTheReturnHub() {
        serviceAt(Duration.ofMinutes(30)).returnTrip(tripId, "marta", HOTEL);

        assertThat(vehicles.parked).containsExactly(Map.entry(vehicleId, HOTEL));
    }

    @Test
    void theTripEndedEventIsPublished() {
        TripReturn tripReturn = serviceAt(Duration.ofMinutes(30)).returnTrip(tripId, "marta", HOTEL);

        assertThat(events.ended).containsExactly(tripReturn);
    }

    @Test
    void theFareComesFromTheContractVersionOfTheReservation() {
        faresByVersion.put(2, new Fare(0, 7, FareFixtures.SURCHARGE_V1));
        martaReservedUnderContractVersion(2);

        TripReturn tripReturn = serviceAt(Duration.ofMinutes(10)).returnTrip(tripId, "marta", HOTEL);

        assertThat(tripReturn.chargeCents()).isEqualTo(70);
        assertThat(tripReturn.contractVersion()).isEqualTo(2);
    }

    @Test
    void aVersionPublishedAfterTheReservationDoesNotChangeTheCharge() {
        faresByVersion.put(2, new Fare(500, 50, new Surcharge(180, 0, 100, 10_000)));

        TripReturn tripReturn = serviceAt(Duration.ofMinutes(30)).returnTrip(tripId, "marta", HOTEL);

        assertThat(tripReturn.chargeCents()).isEqualTo(250);
        assertThat(tripReturn.contractVersion()).isEqualTo(1);
    }

    @Test
    void theTripEndedEventCarriesTheDepositOfTheReservation() {
        serviceAt(Duration.ofMinutes(30)).returnTrip(tripId, "marta", HOTEL);

        assertThat(events.reservations).singleElement().satisfies(reservation -> {
            assertThat(reservation.depositCents()).isEqualTo(FakeReservationPort.DEPOSIT_CENTS);
            assertThat(reservation.paymentAuthorizationId()).isEqualTo("auth-" + reservationId);
        });
    }

    @Test
    void aTenHourTripIsChargedWithTheSurchargeAtTheCap() {
        TripReturn tripReturn = serviceAt(Duration.ofMinutes(600)).returnTrip(tripId, "marta", HOTEL);

        assertThat(tripReturn.charge().surchargeCents()).isEqualTo(2500);
        assertThat(tripReturn.chargeCents()).isEqualTo(5600);
    }

    @Test
    void aShorterMaximumDurationPublishedAfterTheReservationDoesNotAddSurcharge() {
        faresByVersion.put(2, new Fare(100, 5, new Surcharge(180, 5, 10, 2500)));

        TripReturn tripReturn = serviceAt(Duration.ofMinutes(245)).returnTrip(tripId, "marta", HOTEL);

        assertThat(tripReturn.charge().surchargeCents()).isZero();
        assertThat(tripReturn.chargeCents()).isEqualTo(1325);
    }

    @Test
    void theReservationIsCompletedSoTheGuestCanReserveAgain() {
        serviceAt(Duration.ofMinutes(30)).returnTrip(tripId, "marta", HOTEL);

        assertThat(reservations.completed).containsExactly(reservationId);
    }

    @Test
    void aTripWithoutItsReservationIsAnInconsistencyAndChangesNothing() {
        reservations.reservations.clear();

        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).returnTrip(tripId, "marta", HOTEL))
                .isInstanceOf(IllegalStateException.class);
        nothingChanged();
    }

    @ParameterizedTest(name = "com {0} docas livres a devolução é aceite: {1}")
    @CsvSource({"0, false", "1, true", "2, true"})
    void aReturnNeedsAFreeDock(int freeDocks, boolean accepted) {
        hubs.add(new ReturnHubPort.ReturnHub(PRAIA, "Praia da Ribeira", true, freeDocks));
        ReturnService service = serviceAt(Duration.ofMinutes(5));

        if (accepted) {
            assertThat(service.returnTrip(tripId, "marta", PRAIA).hubCode()).isEqualTo(PRAIA);
        } else {
            assertThatThrownBy(() -> service.returnTrip(tripId, "marta", PRAIA)).isInstanceOf(ReturnRefused.class);
        }
    }

    @Test
    void theHubIsLockedBeforeItsFreeDocksAreCounted() {
        serviceAt(Duration.ofMinutes(5)).returnTrip(tripId, "marta", HOTEL);

        assertThat(hubs.locked).containsExactly(HOTEL);
    }

    @Test
    void aFullHubProposesSaoBrasAt650Metres() {
        hubs.add(new ReturnHubPort.ReturnHub(PRAIA, "Praia da Ribeira", true, 0));
        hubs.alternatives.put(PRAIA, new ReturnHubPort.AlternativeHub("sao-bras", "São Brás", 650));

        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).returnTrip(tripId, "marta", PRAIA))
                .isInstanceOfSatisfying(ReturnRefused.class, refused -> {
                    assertThat(refused.rule()).isEqualTo("BR12");
                    assertThat(refused.alternative()).hasValue(new ReturnHubPort.AlternativeHub("sao-bras", "São Brás", 650));
                    assertThat(refused.operatorContact()).isNull();
                });
        assertThat(hubs.searchedRadius).isEqualTo(1000);
        nothingChanged();
    }

    @Test
    void aFullHubWithoutAlternativeGivesTheOperatorContact() {
        hubs.add(new ReturnHubPort.ReturnHub(PRAIA, "Praia da Ribeira", true, 0));

        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).returnTrip(tripId, "marta", PRAIA))
                .isInstanceOfSatisfying(ReturnRefused.class, refused -> {
                    assertThat(refused.rule()).isEqualTo("BR12");
                    assertThat(refused.alternative()).isEmpty();
                    assertThat(refused.operatorContact()).isEqualTo("operacoes@marazul.test");
                });
        nothingChanged();
    }

    @Test
    void aPointOfInterestDoesNotAcceptReturns() {
        hubs.add(new ReturnHubPort.ReturnHub("miradouro", "Miradouro da Costa Norte", false, 0));

        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).returnTrip(tripId, "marta", "miradouro"))
                .isInstanceOfSatisfying(ReturnRefused.class, refused -> {
                    assertThat(refused.rule()).isEqualTo("BR12");
                    assertThat(refused.getMessage()).startsWith("Miradouro da Costa Norte não é um hub e não aceita devoluções.");
                });
        nothingChanged();
    }

    @Test
    void anUnknownHubIsNotFound() {
        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).returnTrip(tripId, "marta", "hub-que-nao-existe"))
                .isInstanceOf(ReturnHubNotFound.class);
        nothingChanged();
    }

    @Test
    void anUnknownTripIsNotFound() {
        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).returnTrip(UUID.randomUUID(), "marta", HOTEL))
                .isInstanceOf(ReturnTripNotFound.class);
        nothingChanged();
    }

    @Test
    void anotherGuestsTripIsNotFoundSoItsExistenceIsNotRevealed() {
        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).returnTrip(tripId, "pedro", HOTEL))
                .isInstanceOf(ReturnTripNotFound.class);
        nothingChanged();
    }

    @Test
    void aTripCannotBeReturnedTwice() {
        ReturnService service = serviceAt(Duration.ofMinutes(5));
        service.returnTrip(tripId, "marta", HOTEL);

        assertThatThrownBy(() -> service.returnTrip(tripId, "marta", HOTEL))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        conflict -> assertThat(conflict.rule()).isEqualTo(ReturnService.TRIP_ALREADY_RETURNED));
        assertThat(returns.saved).hasSize(1);
        assertThat(vehicles.parked).hasSize(1);
    }

    @Test
    void ruiForceClosesATenHourTripAndTheChargeCountsUntilTheClose() {
        TripReturn closed = serviceAt(Duration.ofMinutes(600)).forceClose(tripId);

        assertThat(closed.forced()).isTrue();
        assertThat(closed.hubCode()).isNull();
        assertThat(closed.endedAt()).isEqualTo(STARTED.plus(Duration.ofMinutes(600)));
        assertThat(closed.chargeCents()).isEqualTo(5600);
        assertThat(returns.saved).containsExactly(closed);
    }

    @Test
    void aForcedCloseEndsTheTripOfTheBikeWithoutParkingItAtAHub() {
        serviceAt(Duration.ofMinutes(600)).forceClose(tripId);

        assertThat(vehicles.endedInPlace).containsExactly(vehicleId);
        assertThat(vehicles.parked).isEmpty();
    }

    @Test
    void aForcedClosePublishesTheTripEndedEventSoTheDepositIsSettled() {
        TripReturn closed = serviceAt(Duration.ofMinutes(600)).forceClose(tripId);

        assertThat(events.ended).containsExactly(closed);
        assertThat(reservations.completed).containsExactly(reservationId);
    }

    @Test
    void aForcedCloseUsesTheContractVersionOfTheReservation() {
        faresByVersion.put(2, new Fare(0, 7, FareFixtures.SURCHARGE_V1));
        martaReservedUnderContractVersion(2);

        TripReturn closed = serviceAt(Duration.ofMinutes(10)).forceClose(tripId);

        assertThat(closed.chargeCents()).isEqualTo(70);
        assertThat(closed.contractVersion()).isEqualTo(2);
    }

    @Test
    void aTripAlreadyReturnedCannotBeForceClosed() {
        ReturnService service = serviceAt(Duration.ofMinutes(30));
        service.returnTrip(tripId, "marta", HOTEL);

        assertThatThrownBy(() -> service.forceClose(tripId))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        conflict -> assertThat(conflict.rule()).isEqualTo(ReturnService.TRIP_ALREADY_RETURNED));
        assertThat(returns.saved).hasSize(1);
        assertThat(vehicles.endedInPlace).isEmpty();
    }

    @Test
    void anUnknownTripCannotBeForceClosed() {
        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).forceClose(UUID.randomUUID()))
                .isInstanceOf(ReturnTripNotFound.class);
        nothingChanged();
    }

    @Test
    void aForcedCloseOfATripWithoutItsReservationChangesNothing() {
        reservations.reservations.clear();

        assertThatThrownBy(() -> serviceAt(Duration.ofMinutes(5)).forceClose(tripId))
                .isInstanceOf(IllegalStateException.class);
        nothingChanged();
    }

    static class FakeTrips implements ReturnableTripPort {
        final Map<UUID, ReturnableTrip> byId = new HashMap<>();

        @Override
        public Optional<ReturnableTrip> lockForReturn(UUID tripId) {
            return Optional.ofNullable(byId.get(tripId));
        }
    }

    static class FakeReturns implements TripReturnRepository {
        final List<TripReturn> saved = new ArrayList<>();

        @Override
        public boolean existsFor(UUID tripId) {
            return saved.stream().anyMatch(tripReturn -> tripReturn.tripId().equals(tripId));
        }

        @Override
        public Optional<TripReturn> findByTripId(UUID tripId) {
            return saved.stream().filter(tripReturn -> tripReturn.tripId().equals(tripId)).findFirst();
        }

        @Override
        public Map<UUID, TripReturn> findByTripIds(Collection<UUID> tripIds) {
            return saved.stream()
                    .filter(tripReturn -> tripIds.contains(tripReturn.tripId()))
                    .collect(Collectors.toMap(TripReturn::tripId, Function.identity()));
        }

        @Override
        public void save(TripReturn tripReturn) {
            saved.add(tripReturn);
        }
    }

    static class FakeHubs implements ReturnHubPort {
        final Map<String, ReturnHub> byCode = new HashMap<>();
        final Map<String, AlternativeHub> alternatives = new HashMap<>();
        final List<String> locked = new ArrayList<>();
        long searchedRadius;

        void add(ReturnHub hub) {
            byCode.put(hub.code(), hub);
        }

        @Override
        public Optional<ReturnHub> lockForReturn(String hubCode) {
            locked.add(hubCode);
            return Optional.ofNullable(byCode.get(hubCode));
        }

        @Override
        public Optional<AlternativeHub> nearestWithFreeDocks(String hubCode, long radiusMeters) {
            searchedRadius = radiusMeters;
            return Optional.ofNullable(alternatives.get(hubCode));
        }
    }

    static class FakeVehicles implements VehicleReturnPort {
        final List<Map.Entry<UUID, String>> parked = new ArrayList<>();
        final List<UUID> endedInPlace = new ArrayList<>();

        @Override
        public void parkAt(UUID vehicleId, String hubCode) {
            parked.add(Map.entry(vehicleId, hubCode));
        }

        @Override
        public void endTripInPlace(UUID vehicleId) {
            endedInPlace.add(vehicleId);
        }
    }

    static class FakeEvents implements TripEventsPort {
        final List<TripReturn> ended = new ArrayList<>();
        final List<ReservationSnapshot> reservations = new ArrayList<>();

        @Override
        public void tripEnded(ReturnableTrip trip, ReservationSnapshot reservation, TripReturn tripReturn) {
            ended.add(tripReturn);
            reservations.add(reservation);
        }
    }
}
