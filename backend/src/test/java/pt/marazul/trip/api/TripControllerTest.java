package pt.marazul.trip.api;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pt.marazul.booking.api.BookingReservationFacade;
import pt.marazul.booking.application.ReservationActivationService;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.ContractMinimumBatteryAdapter;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.support.FixedContractFacade;
import pt.marazul.trip.application.AutonomyPort;
import pt.marazul.trip.application.DestinationPort;
import pt.marazul.trip.application.FakeAutonomyPort;
import pt.marazul.trip.application.FarePort;
import pt.marazul.trip.application.FleetVehiclePort;
import pt.marazul.trip.application.ReturnHubPort;
import pt.marazul.trip.application.ReturnService;
import pt.marazul.trip.application.ReturnableTripPort;
import pt.marazul.trip.application.TripEventsPort;
import pt.marazul.trip.application.TripPaymentPort;
import pt.marazul.trip.application.TripSettlement;
import pt.marazul.trip.application.TripService;
import pt.marazul.trip.application.UnlockService;
import pt.marazul.trip.application.VehicleReturnPort;
import pt.marazul.trip.domain.FareFixtures;
import pt.marazul.trip.domain.ReturnPolicy;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;
import pt.marazul.trip.domain.TripReturn;
import pt.marazul.trip.infrastructure.BookingReservationAdapter;
import pt.marazul.trip.infrastructure.ContractPickupWindowAdapter;
import pt.marazul.trip.infrastructure.ContractReturnDeadlineAdapter;
import pt.marazul.trip.infrastructure.InMemoryTripRepository;
import pt.marazul.trip.infrastructure.InMemoryTripReturnRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TripController.class)
@Import({SecurityConfiguration.class, UnlockService.class, TripService.class, BookingReservationAdapter.class,
        ContractPickupWindowAdapter.class, ContractReturnDeadlineAdapter.class, InMemoryTripRepository.class,
        BookingReservationFacade.class, ReservationService.class, ReservationActivationService.class,
        InMemoryVehicleRepository.class, ReturnService.class, InMemoryTripReturnRepository.class,
        InMemoryReservationRepository.class, FixedContractFacade.class, ContractMinimumBatteryAdapter.class,
        TripControllerTest.FixedTime.class, pt.marazul.support.BookingPortsTestConfig.class})
class TripControllerTest {
    static final Instant NOW = Instant.parse("2026-12-01T15:17:00Z");
    private static final String MARTA_TOKEN = "Bearer sessao-da-marta";
    private static final String PEDRO_TOKEN = "Bearer sessao-do-pedro";
    private static final String VIEWPOINT = "miradouro-costa-norte";
    private static final String BEACH = "praia-da-ribeira";

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        FleetVehiclePort fleetVehiclePort() {
            return vehicleId -> Optional.of(new FleetVehiclePort.TripVehicle("B-17", TripFixtures.HUB));
        }

        @Bean
        DestinationPort destinationPort() {
            return Set.of(VIEWPOINT, BEACH)::contains;
        }

        @Bean
        AutonomyPort autonomyPort() {
            return new FakeAutonomyPort(new BigDecimal("24.3"));
        }

        @Bean
        FarePort farePort() {
            return version -> FareFixtures.CONTRACT_V1;
        }

        @Bean
        ReturnableTripPort returnableTripPort(InMemoryTripRepository trips) {
            return tripId -> trips.findById(tripId).map(trip -> new ReturnableTripPort.ReturnableTrip(trip.id(),
                    trip.reservationId(), trip.guestId(), trip.vehicleId(), trip.startedAt()));
        }

        @Bean
        HubTable hubTable() {
            return new HubTable();
        }

        @Bean
        VehicleReturnPort vehicleReturnPort() {
            return new VehicleReturnPort() {
                @Override
                public void parkAt(UUID vehicleId, String hubCode) {
                    // a frota não interessa a estes testes do controlador
                }

                @Override
                public void endTripInPlace(UUID vehicleId) {
                    // a frota não interessa a estes testes do controlador
                }
            };
        }

        @Bean
        SettlementTable settlementTable() {
            return new SettlementTable();
        }

        @Bean
        TripEventsPort tripEventsPort(SettlementTable settlements) {
            return (trip, reservation, tripReturn) -> settlements.settle(tripReturn.tripId(), reservation.depositCents(),
                    tripReturn.chargeCents());
        }

        @Bean
        ReturnPolicy returnPolicy() {
            return new ReturnPolicy(1000, "operacoes@marazul.test");
        }
    }

    static class SettlementTable implements TripPaymentPort {
        private final Map<UUID, TripSettlement> settlements = new ConcurrentHashMap<>();

        void settle(UUID tripId, long depositCents, long chargeCents) {
            long captured = Math.min(depositCents, chargeCents);
            settlements.put(tripId, new TripSettlement(depositCents, captured, depositCents - captured,
                    chargeCents - captured, TripSettlement.Status.CAPTURED, false, 0));
        }

        void put(UUID tripId, TripSettlement settlement) {
            settlements.put(tripId, settlement);
        }

        @Override
        public Optional<TripSettlement> settlementOf(UUID tripId) {
            return Optional.ofNullable(settlements.get(tripId));
        }

        @Override
        public Map<UUID, TripSettlement> settlementsOfGuest(String guestId) {
            return new HashMap<>(settlements);
        }
    }

    static class HubTable implements ReturnHubPort {
        private final Map<String, ReturnHub> hubs = new ConcurrentHashMap<>();
        private final Map<String, AlternativeHub> alternatives = new ConcurrentHashMap<>();

        void add(ReturnHub hub) {
            hubs.put(hub.code(), hub);
        }

        void propose(String fullHub, AlternativeHub alternative) {
            alternatives.put(fullHub, alternative);
        }

        @Override
        public Optional<ReturnHub> lockForReturn(String hubCode) {
            return Optional.ofNullable(hubs.get(hubCode));
        }

        @Override
        public Optional<AlternativeHub> nearestWithFreeDocks(String hubCode, long radiusMeters) {
            return Optional.ofNullable(alternatives.get(hubCode));
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    VehicleRepository vehicles;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    InMemoryTripRepository trips;

    @Autowired
    InMemoryTripReturnRepository tripReturns;

    @Autowired
    SettlementTable settlementTable;

    @Autowired
    HubTable hubTable;

    @MockitoBean
    JwtService jwt;

    @MockitoBean
    GuestLoginService guestLogin;

    @MockitoBean
    StaffAccountService staffAccounts;

    private final UUID marta = UUID.randomUUID();
    private final UUID pedro = UUID.randomUUID();

    @BeforeEach
    void guestsAreLoggedIn() {
        when(guestLogin.session("sessao-da-marta")).thenReturn(Optional.of(session(marta, "Marta")));
        when(guestLogin.session("sessao-do-pedro")).thenReturn(Optional.of(session(pedro, "Pedro")));
    }

    private static GuestSession session(UUID guestId, String name) {
        return new GuestSession(guestId, name, Instant.parse("2999-01-01T00:00:00Z"));
    }

    private UUID reservationFor(UUID guestId, String startsAt) {
        UUID vehicleId = UUID.randomUUID();
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));
        return pt.marazul.support.ReservationFixtures.reserved(reservationRepository, vehicles, vehicleId,
                guestId.toString(), Instant.parse(startsAt));
    }

    private ResultActions unlock(String token, String body) throws Exception {
        var request = post("/api/trips").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(token == null ? request : request.header(AUTHORIZATION, token));
    }

    private static String body(Object reservationId, String destination) {
        return destination == null ? "{\"reservationId\":\"" + reservationId + "\"}"
                : "{\"reservationId\":\"" + reservationId + "\",\"destinationCode\":\"" + destination + "\"}";
    }

    @Test
    void unlockingInsideTheWindowStartsATripWithoutADestination() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, null)).andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.reservationId").value(id.toString()))
                .andExpect(jsonPath("$.vehicleId").isNotEmpty())
                .andExpect(jsonPath("$.vehicleCode").value("B-17"))
                .andExpect(jsonPath("$.startedAt").value("2026-12-01T15:17:00Z"))
                .andExpect(jsonPath("$.originHubCode").value("hotel-alvina-mar"))
                .andExpect(jsonPath("$.destinationCode").doesNotExist())
                .andExpect(jsonPath("$.returnRequiredPercentage").doesNotExist())
                .andExpect(jsonPath("$.returnWarning").doesNotExist());
    }

    @Test
    void aDestinationIsEchoedWithTheReturnRequirement() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, VIEWPOINT)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.destinationCode").value(VIEWPOINT))
                .andExpect(jsonPath("$.returnRequiredPercentage").value(24.3));
    }

    @Test
    void aGuestIdInTheBodyIsIgnoredAndTheTokenGuestIsUsed() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(PEDRO_TOKEN, "{\"reservationId\":\"" + id + "\",\"guestId\":\"" + marta + "\"}")
                .andExpect(status().isForbidden());
        unlock(MARTA_TOKEN, "{\"reservationId\":\"" + id + "\",\"guestId\":\"" + pedro + "\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void anUnknownDestinationIs400WithTheInvalidRequestType() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, "sitio-desconhecido")).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:pedido-invalido"))
                .andExpect(jsonPath("$.detail").value("Destino desconhecido."));
    }

    @Test
    void aDestinationLongerThan64CharactersIs400() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, "a".repeat(65))).andExpect(status().isBadRequest());
    }

    @Test
    void unlockingAfterTheWindowIsA422WithBr6() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:01:59Z");

        unlock(MARTA_TOKEN, body(id, null)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("BR6"));
    }

    @Test
    void anotherGuestsReservationIsForbidden() throws Exception {
        UUID id = reservationFor(pedro, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, null)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Sem permissão"));
    }

    @Test
    void anUnknownReservationIsNotFound() throws Exception {
        unlock(MARTA_TOKEN, body(UUID.randomUUID(), null)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-encontrado"));
    }

    @Test
    void aMalformedRequestIsA400() throws Exception {
        unlock(MARTA_TOKEN, body("not-a-uuid", null)).andExpect(status().isBadRequest());
    }

    @Test
    void withoutATokenUnlockingIs401() throws Exception {
        unlock(null, body(UUID.randomUUID(), null)).andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotUnlock() throws Exception {
        mvc.perform(post("/api/trips").with(csrf()).with(user("rui.sampaio").roles("COORDINATOR"))
                .contentType(MediaType.APPLICATION_JSON).content(body(UUID.randomUUID(), null)))
                .andExpect(status().isForbidden());
    }

    @Test
    void theGuestReadsHerOwnTripWithItsReturnWarning() throws Exception {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", marta.toString())
                .withReturnWarning(new ReturnWarning(Instant.parse("2026-12-01T15:20:03Z"), 24)));

        mvc.perform(get("/api/trips/{id}", trip.id()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(trip.id().toString()))
                .andExpect(jsonPath("$.returnRequiredPercentage").value(24.3))
                .andExpect(jsonPath("$.returnWarning.issuedAt").value("2026-12-01T15:20:03Z"))
                .andExpect(jsonPath("$.returnWarning.batteryPercentage").value(24));
    }

    @Test
    void anotherGuestsTripIsNotFound() throws Exception {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", marta.toString()));

        mvc.perform(get("/api/trips/{id}", trip.id()).header(AUTHORIZATION, PEDRO_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-encontrado"));
    }

    @Test
    void anUnknownTripIsNotFound() throws Exception {
        mvc.perform(get("/api/trips/{id}", UUID.randomUUID()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutATokenReadingATripIs401() throws Exception {
        mvc.perform(get("/api/trips/{id}", UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotReadATrip() throws Exception {
        mvc.perform(get("/api/trips/{id}", UUID.randomUUID()).with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden());
    }

    private String startedTrip(UUID guestId, String token) throws Exception {
        UUID id = reservationFor(guestId, "2026-12-01T15:02:00Z");
        String created = unlock(token, body(id, null)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(created, "$.id");
    }

    private ResultActions giveBack(String token, String tripId, String hubCode) throws Exception {
        var request = post("/api/trips/{id}/return", tripId).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(hubCode == null ? "{}" : "{\"hubCode\":\"" + hubCode + "\"}");
        return mvc.perform(token == null ? request : request.header(AUTHORIZATION, token));
    }

    @Test
    void returningAtAHubWithAFreeDockEndsTheTripAndShowsTheCharge() throws Exception {
        hubTable.add(new ReturnHubPort.ReturnHub("hotel-alvina-mar", "Hotel Alvina Mar", true, 3));
        String tripId = startedTrip(marta, MARTA_TOKEN);

        giveBack(MARTA_TOKEN, tripId, "hotel-alvina-mar").andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(tripId))
                .andExpect(jsonPath("$.hubCode").value("hotel-alvina-mar"))
                .andExpect(jsonPath("$.endedAt").value("2026-12-01T15:17:00Z"))
                .andExpect(jsonPath("$.durationSeconds").value(0))
                .andExpect(jsonPath("$.contractVersion").value(1))
                .andExpect(jsonPath("$.chargedMinutes").value(0))
                .andExpect(jsonPath("$.unlockFeeCents").value(100))
                .andExpect(jsonPath("$.timeCents").value(0))
                .andExpect(jsonPath("$.surchargeMinutes").value(0))
                .andExpect(jsonPath("$.surchargeCents").value(0))
                .andExpect(jsonPath("$.chargeCents").value(100))
                .andExpect(jsonPath("$.settlement.depositCents").value(2500))
                .andExpect(jsonPath("$.settlement.capturedCents").value(100))
                .andExpect(jsonPath("$.settlement.releasedCents").value(2400))
                .andExpect(jsonPath("$.settlement.extraCents").value(0))
                .andExpect(jsonPath("$.settlement.status").value("CAPTURED"))
                .andExpect(jsonPath("$.settlement.retrying").value(false));
        mvc.perform(get("/api/trips/{id}", tripId).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripReturn.hubCode").value("hotel-alvina-mar"))
                .andExpect(jsonPath("$.tripReturn.chargeCents").value(100))
                .andExpect(jsonPath("$.tripReturn.settlement.capturedCents").value(100));
    }

    @Test
    void aTripInProgressHasNoReturn() throws Exception {
        String tripId = startedTrip(marta, MARTA_TOKEN);

        mvc.perform(get("/api/trips/{id}", tripId).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripReturn").doesNotExist());
    }

    @Test
    void aFullHubIsA422WithBr12AndTheAlternativeHub() throws Exception {
        hubTable.add(new ReturnHubPort.ReturnHub("praia-da-ribeira", "Praia da Ribeira", true, 0));
        hubTable.propose("praia-da-ribeira", new ReturnHubPort.AlternativeHub("sao-bras", "São Brás", 650));
        String tripId = startedTrip(marta, MARTA_TOKEN);

        giveBack(MARTA_TOKEN, tripId, "praia-da-ribeira").andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:regra-de-negocio"))
                .andExpect(jsonPath("$.rule").value("BR12"))
                .andExpect(jsonPath("$.alternativeHubCode").value("sao-bras"))
                .andExpect(jsonPath("$.alternativeHubName").value("São Brás"))
                .andExpect(jsonPath("$.alternativeHubDistanceMeters").value(650))
                .andExpect(jsonPath("$.operatorContact").doesNotExist());
    }

    @Test
    void aFullHubWithoutAlternativeIsA422WithTheOperatorContact() throws Exception {
        hubTable.add(new ReturnHubPort.ReturnHub("praia-cheia", "Praia da Ribeira", true, 0));
        String tripId = startedTrip(marta, MARTA_TOKEN);

        giveBack(MARTA_TOKEN, tripId, "praia-cheia").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("BR12"))
                .andExpect(jsonPath("$.alternativeHubCode").doesNotExist())
                .andExpect(jsonPath("$.operatorContact").value("operacoes@marazul.test"));
    }

    @Test
    void returningTwiceIsA409() throws Exception {
        hubTable.add(new ReturnHubPort.ReturnHub("hotel-alvina-mar", "Hotel Alvina Mar", true, 3));
        String tripId = startedTrip(marta, MARTA_TOKEN);
        giveBack(MARTA_TOKEN, tripId, "hotel-alvina-mar").andExpect(status().isOk());

        giveBack(MARTA_TOKEN, tripId, "hotel-alvina-mar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.rule").value(ReturnService.TRIP_ALREADY_RETURNED));
    }

    @Test
    void anotherGuestsTripCannotBeReturned() throws Exception {
        hubTable.add(new ReturnHubPort.ReturnHub("hotel-alvina-mar", "Hotel Alvina Mar", true, 3));
        String tripId = startedTrip(marta, MARTA_TOKEN);

        giveBack(PEDRO_TOKEN, tripId, "hotel-alvina-mar").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-encontrado"));
        giveBack(MARTA_TOKEN, tripId, "hotel-alvina-mar").andExpect(status().isOk());
    }

    @Test
    void anUnknownHubIsA400() throws Exception {
        String tripId = startedTrip(marta, MARTA_TOKEN);

        giveBack(MARTA_TOKEN, tripId, "hub-desconhecido").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:pedido-invalido"));
    }

    @Test
    void aReturnWithoutAHubIsA400() throws Exception {
        String tripId = startedTrip(marta, MARTA_TOKEN);

        giveBack(MARTA_TOKEN, tripId, null).andExpect(status().isBadRequest());
        giveBack(MARTA_TOKEN, tripId, " ").andExpect(status().isBadRequest());
    }

    @Test
    void returningRequiresAGuestSession() throws Exception {
        giveBack(null, UUID.randomUUID().toString(), "hotel-alvina-mar").andExpect(status().isUnauthorized());
        mvc.perform(post("/api/trips/{id}/return", UUID.randomUUID()).with(csrf())
                        .with(user("rui.sampaio").roles("COORDINATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"hubCode\":\"hotel-alvina-mar\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void listsFinishedAndOngoingTripsWithDurationBreakdownAndPendingAmount() throws Exception {
        Trip finishedOne = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-01",
                marta.toString(), NOW.minus(Duration.ofHours(12)), "hotel-alvina-mar", null, null, null));
        Trip finishedTwo = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-02",
                marta.toString(), NOW.minus(Duration.ofHours(11)), "hotel-alvina-mar", null, null, null));
        Trip ongoing = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-03",
                marta.toString(), NOW.minus(Duration.ofMinutes(15)), "hotel-alvina-mar", null, null, null));
        trips.save(TripFixtures.withoutDestination("B-04", pedro.toString()));

        tripReturns.save(TripReturn.of(finishedOne.id(), finishedOne.startedAt(), "hotel-alvina-mar",
                finishedOne.startedAt().plus(Duration.ofMinutes(30)), 1, FareFixtures.CONTRACT_V1));
        tripReturns.save(TripReturn.of(finishedTwo.id(), finishedTwo.startedAt(), "praia-da-ribeira",
                finishedTwo.startedAt().plus(Duration.ofMinutes(600)), 1, FareFixtures.CONTRACT_V1));
        settlementTable.put(finishedOne.id(),
                new TripSettlement(2500, 250, 2250, 0, TripSettlement.Status.CAPTURED, false, 0));
        settlementTable.put(finishedTwo.id(),
                new TripSettlement(2500, 2500, 0, 3100, TripSettlement.Status.PENDING, false, 3100));

        mvc.perform(get("/api/trips?mine").header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(ongoing.id().toString()))
                .andExpect(jsonPath("$[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[0].durationSeconds").value(900))
                .andExpect(jsonPath("$[0].unlockFeeCents").value(100))
                .andExpect(jsonPath("$[0].timeCents").value(75))
                .andExpect(jsonPath("$[0].surchargeCents").value(0))
                .andExpect(jsonPath("$[0].pendingCents").value(0))
                .andExpect(jsonPath("$[1].id").value(finishedTwo.id().toString()))
                .andExpect(jsonPath("$[1].status").value("FINISHED"))
                .andExpect(jsonPath("$[1].surchargeCents").value(2500))
                .andExpect(jsonPath("$[1].pendingCents").value(3100))
                .andExpect(jsonPath("$[2].id").value(finishedOne.id().toString()))
                .andExpect(jsonPath("$[2].status").value("FINISHED"))
                .andExpect(jsonPath("$[2].chargeCents").value(250));
    }

    @Test
    void requestingAnotherGuestsHistoryIsForbidden() throws Exception {
        mvc.perform(get("/api/trips").param("guestId", pedro.toString()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));
        mvc.perform(get("/api/trips").param("mine", "false").header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));
    }

    @Test
    void historyRequiresAGuestSession() throws Exception {
        mvc.perform(get("/api/trips?mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/trips?mine").with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidGuestBearerTokenWithStaffCookieReturns401OnHistoryInsteadOf403() throws Exception {
        UUID adminId = UUID.randomUUID();
        when(jwt.parse("staff-jwt"))
                .thenReturn(Optional.of(new JwtService.Claims(adminId, "sofia@marazul.test", StaffRole.ADMINISTRATOR)));
        when(staffAccounts.findActive(adminId))
                .thenReturn(Optional.of(new StaffAccount(adminId, "sofia@marazul.test", "Sofia", "hash",
                        StaffRole.ADMINISTRATOR, true)));
        when(guestLogin.session("token-expirado")).thenReturn(Optional.empty());

        Cookie staffCookie = new Cookie(IdentityController.AUTH_COOKIE, "staff-jwt");
        mvc.perform(get("/api/trips?mine").cookie(staffCookie)).andExpect(status().isForbidden());
        mvc.perform(get("/api/trips?mine").cookie(staffCookie).header(AUTHORIZATION, "Bearer token-expirado"))
                .andExpect(status().isUnauthorized());
    }
}
