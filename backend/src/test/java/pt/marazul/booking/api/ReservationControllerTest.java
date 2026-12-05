package pt.marazul.booking.api;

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
import pt.marazul.booking.application.BookingMetrics;
import pt.marazul.booking.application.BookingTermsPort;
import pt.marazul.booking.application.DepositPort;
import pt.marazul.booking.application.DepositRefused;
import pt.marazul.booking.application.GuestEligibilityPort;
import pt.marazul.booking.application.ReservationActivationService;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.ContractMinimumBatteryAdapter;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.support.FixedContractFacade;
import pt.marazul.support.NoOpBookingMetrics;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReservationController.class)
@Import({SecurityConfiguration.class, ReservationService.class, ReservationActivationService.class, InMemoryVehicleRepository.class, InMemoryReservationRepository.class,
        FixedContractFacade.class, ContractMinimumBatteryAdapter.class, ReservationControllerTest.FixedTime.class})
class ReservationControllerTest {
    private static final Instant NOW = Instant.parse("2026-11-20T09:00:00Z");
    private static final String MARTA_TOKEN = "Bearer sessao-da-marta";
    private static final BookingTermsPort.BookingTerms CONTRACT_TERMS =
            new BookingTermsPort.BookingTerms(25, Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1);
    private static final java.util.concurrent.atomic.AtomicReference<BookingTermsPort.BookingTerms> TERMS =
            new java.util.concurrent.atomic.AtomicReference<>(CONTRACT_TERMS);
    private static final Instant TOMORROW_10H = Instant.parse("2026-11-21T10:00:00Z");
    private static final String RUI_TOKEN = "Bearer sessao-do-rui";

    /** Relógio fixo no passado e termos do contrato (25 %, 15 min, 240 min, 25 €). */
    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        BookingMetrics bookingMetrics() {
            return new NoOpBookingMetrics();
        }

        @Bean
        BookingTermsPort bookingTermsPort() {
            return () -> TERMS.get();
        }
    }

    @Autowired MockMvc mvc;
    @Autowired VehicleRepository vehicles;
    @Autowired ReservationRepository reservations;

    @MockitoBean DepositPort deposit;
    @MockitoBean GuestEligibilityPort eligibility;
    @MockitoBean JwtService jwt;
    @MockitoBean GuestLoginService guestLogin;
    @MockitoBean StaffAccountService staffAccounts;

    private final UUID marta = UUID.randomUUID();
    private final UUID rui = UUID.randomUUID();
    private UUID vehicleId;

    @BeforeEach
    void setUp() {
        TERMS.set(CONTRACT_TERMS);
        when(guestLogin.session("sessao-da-marta")).thenReturn(Optional.of(session(marta, "Marta")));
        when(guestLogin.session("sessao-do-rui")).thenReturn(Optional.of(session(rui, "Rui")));
        when(deposit.preAuthorize(any(), anyLong(), any())).thenReturn("sim_1");
        vehicleId = UUID.randomUUID();
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));
    }

    private static GuestSession session(UUID guestId, String name) {
        return new GuestSession(guestId, name, Instant.parse("2999-01-01T00:00:00Z"));
    }

    private ResultActions book(String token, String body) throws Exception {
        var request = post("/api/bookings").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(token == null ? request : request.header(AUTHORIZATION, token));
    }

    private ResultActions bookVehicle(String token) throws Exception {
        return book(token, "{\"vehicleId\":\"%s\"}".formatted(vehicleId));
    }

    // --- POST /api/bookings ---

    @Test
    void theAuthenticatedGuestReservesAndGets201WithTheReservation() throws Exception {
        bookVehicle(MARTA_TOKEN)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.vehicleId").value(vehicleId.toString()))
                .andExpect(jsonPath("$.vehicleCode").value("B-17"))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.startsAt").value("2026-11-20T09:00:00Z"))
                .andExpect(jsonPath("$.expiresAt").value("2026-11-20T09:15:00Z"))
                .andExpect(jsonPath("$.endsAt").value("2026-11-20T13:00:00Z"))
                .andExpect(jsonPath("$.depositCents").value(2500));
    }

    @Test
    void anOmittedPaymentMethodDefaultsToTokVisa() throws Exception {
        bookVehicle(MARTA_TOKEN).andExpect(status().isCreated());

        verify(deposit).preAuthorize(marta.toString(), 2500, "tok_visa");
    }

    @Test
    void anExplicitPaymentMethodIsPassedOn() throws Exception {
        when(deposit.preAuthorize(marta.toString(), 2500, "tok_mastercard")).thenReturn("sim_2");

        book(MARTA_TOKEN, "{\"vehicleId\":\"%s\",\"paymentMethod\":\"tok_mastercard\"}".formatted(vehicleId))
                .andExpect(status().isCreated());

        verify(deposit).preAuthorize(marta.toString(), 2500, "tok_mastercard");
    }

    @Test
    void aGuestIdInTheBodyIsIgnoredAndTheTokenGuestIsUsed() throws Exception {
        book(MARTA_TOKEN, "{\"vehicleId\":\"%s\",\"guestId\":\"%s\"}".formatted(vehicleId, rui))
                .andExpect(status().isCreated());

        verify(deposit).preAuthorize(marta.toString(), 2500, "tok_visa");
        verify(deposit, never()).preAuthorize(org.mockito.ArgumentMatchers.eq(rui.toString()), anyLong(), any());
    }

    @Test
    void withoutATokenTheAnswerIs401AsProblemDetails() throws Exception {
        bookVehicle(null)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-autenticado"));
    }

    @Test
    void anUnknownGuestTokenIs401() throws Exception {
        bookVehicle("Bearer sessao-desconhecida").andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotReserveAndGets403AsProblemDetails() throws Exception {
        mvc.perform(post("/api/bookings").with(csrf()).with(user("rui.sampaio").roles("COORDINATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"vehicleId\":\"%s\"}".formatted(vehicleId)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));

        verify(deposit, never()).preAuthorize(any(), anyLong(), any());
    }

    @Test
    void aPaymentMethodOf65CharactersIs400AsProblemDetailsAndNeverPreAuthorizes() throws Exception {
        book(MARTA_TOKEN, "{\"vehicleId\":\"%s\",\"paymentMethod\":\"%s\"}".formatted(vehicleId, "t".repeat(65)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verify(deposit, never()).preAuthorize(any(), anyLong(), any());
    }

    @Test
    void aPaymentMethodOf64CharactersIsAcceptedAndPassedOn() throws Exception {
        String method = "t".repeat(64);
        when(deposit.preAuthorize(marta.toString(), 2500, method)).thenReturn("sim_2");

        book(MARTA_TOKEN, "{\"vehicleId\":\"%s\",\"paymentMethod\":\"%s\"}".formatted(vehicleId, method))
                .andExpect(status().isCreated());

        verify(deposit).preAuthorize(marta.toString(), 2500, method);
    }

    @Test
    void aBodyWithoutVehicleIdIs400AsProblemDetails() throws Exception {
        book(MARTA_TOKEN, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void br1ForAVehicleInMaintenanceIs422WithTheRule() throws Exception {
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.MAINTENANCE));

        bookVehicle(MARTA_TOKEN)
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value("BR1"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"));
    }

    @Test
    void br8ForASecondActiveReservationIs422WithTheRule() throws Exception {
        bookVehicle(MARTA_TOKEN).andExpect(status().isCreated());
        UUID other = UUID.randomUUID();
        vehicles.save(new Vehicle(other, "B-18", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));

        book(MARTA_TOKEN, "{\"vehicleId\":\"%s\"}".formatted(other))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("BR8"));
    }

    @Test
    void br9ForADeclinedDepositIs422WithTheRule() throws Exception {
        when(deposit.preAuthorize(any(), anyLong(), any())).thenThrow(new DepositRefused("recusado"));

        bookVehicle(MARTA_TOKEN)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("BR9"));
    }

    @Test
    void br14ForAnIneligibleGuestIs422WithTheRule() throws Exception {
        doThrow(new ReservationRuleViolation("BR14", "Menor sem autorização de um adulto."))
                .when(eligibility).assertCanReserve(any(), any());

        bookVehicle(MARTA_TOKEN)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("BR14"));
    }

    @Test
    void br7ForAVehicleAlreadyReservedByAnotherGuestIs409WithTheRule() throws Exception {
        bookVehicle(RUI_TOKEN).andExpect(status().isCreated());

        bookVehicle(MARTA_TOKEN)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value("BR7"));
    }

    // --- GET /api/bookings/{id} ---

    private Reservation reservationOf(UUID guest) {
        return reservations.insert(Reservation.immediate(UUID.randomUUID(), vehicleId, guest.toString(), NOW,
                Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1));
    }

    @Test
    void theOwnerReadsHerReservationWithTheSameBodyAsTheCreation() throws Exception {
        Reservation reservation = reservationOf(marta);

        mvc.perform(get("/api/bookings/{id}", reservation.id()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reservation.id().toString()))
                .andExpect(jsonPath("$.vehicleId").value(vehicleId.toString()))
                .andExpect(jsonPath("$.vehicleCode").value("B-17"))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.startsAt").value("2026-11-20T09:00:00Z"))
                .andExpect(jsonPath("$.expiresAt").value("2026-11-20T09:15:00Z"))
                .andExpect(jsonPath("$.endsAt").value("2026-11-20T13:00:00Z"))
                .andExpect(jsonPath("$.depositCents").value(2500));
    }

    @Test
    void anotherGuestsReservationIs404AsProblemDetailsInPortuguese() throws Exception {
        Reservation reservation = reservationOf(rui);

        mvc.perform(get("/api/bookings/{id}", reservation.id()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-encontrado"))
                .andExpect(jsonPath("$.detail").value("Reserva não encontrada."));
    }

    @Test
    void anUnknownReservationIs404() throws Exception {
        mvc.perform(get("/api/bookings/{id}", UUID.randomUUID()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Reserva não encontrada."));
    }

    @Test
    void readingWithoutATokenIs401() throws Exception {
        mvc.perform(get("/api/bookings/{id}", reservationOf(marta).id()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void staffCannotReadAReservationAndGets403() throws Exception {
        mvc.perform(get("/api/bookings/{id}", reservationOf(marta).id()).with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    // --- GET /api/bookings/terms ---

    @Test
    void theGuestReadsTheContractTerms() throws Exception {
        mvc.perform(get("/api/bookings/terms").header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.depositCents").value(2500))
                .andExpect(jsonPath("$.pickupWindowMinutes").value(15))
                .andExpect(jsonPath("$.maxDurationMinutes").value(240));
    }

    @Test
    void theTermsComeFromThePortAndAreNotConstants() throws Exception {
        TERMS.set(new BookingTermsPort.BookingTerms(30, Duration.ofMinutes(10), Duration.ofMinutes(180), 4000, 2));

        mvc.perform(get("/api/bookings/terms").header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depositCents").value(4000))
                .andExpect(jsonPath("$.pickupWindowMinutes").value(10))
                .andExpect(jsonPath("$.maxDurationMinutes").value(180));
    }

    @Test
    void readingTheTermsWithoutATokenIs401() throws Exception {
        mvc.perform(get("/api/bookings/terms")).andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotReadTheTermsAndGets403() throws Exception {
        mvc.perform(get("/api/bookings/terms").with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void theLiteralTermsRouteDoesNotSwallowTheIdRoute() throws Exception {
        mvc.perform(get("/api/bookings/{id}", reservationOf(marta).id()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk());
        mvc.perform(get("/api/bookings/terms").header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.depositCents").value(2500));
    }

    private String scheduledBody(Instant startsAt) {
        return "{\"vehicleId\":\"%s\",\"startsAt\":\"%s\"}".formatted(vehicleId, startsAt);
    }

    private UUID bookedByMarta() throws Exception {
        String response = book(MARTA_TOKEN, scheduledBody(TOMORROW_10H)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(com.jayway.jsonpath.JsonPath.read(response, "$.id"));
    }

    @Test
    void aScheduledBookingIs201KeepsTheRequestedStartAndExposesTheHubWithoutACancellation() throws Exception {
        book(MARTA_TOKEN, scheduledBody(TOMORROW_10H))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.hubId").value("hotel-alvina-mar"))
                .andExpect(jsonPath("$.vehicleCode").value("B-17"))
                .andExpect(jsonPath("$.startsAt").value("2026-11-21T10:00:00Z"))
                .andExpect(jsonPath("$.expiresAt").value("2026-11-21T10:15:00Z"))
                .andExpect(jsonPath("$.endsAt").value("2026-11-21T14:00:00Z"))
                .andExpect(jsonPath("$.cancelledAt").doesNotExist())
                .andExpect(jsonPath("$.pickupClosesAt").doesNotExist());
        verify(eligibility).assertCanReserve(marta.toString(), TOMORROW_10H);
    }

    @Test
    void aStartThatIsNotInTheFutureIs400WithTheInvalidRequestTypeAndNeverPreAuthorizes() throws Exception {
        book(MARTA_TOKEN, scheduledBody(NOW))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:pedido-invalido"))
                .andExpect(jsonPath("$.detail").value("A hora de início tem de ser no futuro."));

        verify(deposit, never()).preAuthorize(any(), anyLong(), any());
    }

    @Test
    void aScheduledBookingOverlappingAnotherIs409WithBr7UntilTheMaximumDurationEnds() throws Exception {
        book(MARTA_TOKEN, scheduledBody(TOMORROW_10H)).andExpect(status().isCreated());

        book(RUI_TOKEN, scheduledBody(TOMORROW_10H.plus(Duration.ofMinutes(239))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.rule").value("BR7"))
                .andExpect(jsonPath("$.detail").value("A bicicleta já está reservada nesse período."));
        book(RUI_TOKEN, scheduledBody(TOMORROW_10H.plus(Duration.ofMinutes(240)))).andExpect(status().isCreated());
    }

    @Test
    void mineListsOnlyTheCallersReservations() throws Exception {
        book(MARTA_TOKEN, scheduledBody(TOMORROW_10H)).andExpect(status().isCreated());

        mvc.perform(get("/api/bookings/mine").header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].vehicleCode").value("B-17"))
                .andExpect(jsonPath("$[0].hubId").value("hotel-alvina-mar"));
        mvc.perform(get("/api/bookings/mine").header(AUTHORIZATION, RUI_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void mineWithoutATokenIs401AndForStaffIs403() throws Exception {
        mvc.perform(get("/api/bookings/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/bookings/mine").with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void theOwnerCancelsAndTheDepositIsReleasedAndTheReservationLeavesMine() throws Exception {
        UUID id = bookedByMarta();

        mvc.perform(delete("/api/bookings/{id}", id).with(csrf()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledAt").value("2026-11-20T09:00:00Z"));

        verify(deposit).release("sim_1");
        mvc.perform(get("/api/bookings/mine").header(AUTHORIZATION, MARTA_TOKEN)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void anotherGuestCancellingIs403AsProblemDetailsAndNothingIsReleased() throws Exception {
        UUID id = bookedByMarta();

        mvc.perform(delete("/api/bookings/{id}", id).with(csrf()).header(AUTHORIZATION, RUI_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"))
                .andExpect(jsonPath("$.detail").value("Esta reserva pertence a outro hóspede."));

        verify(deposit, never()).release(any());
    }

    @Test
    void cancellingAnUnknownReservationIs404() throws Exception {
        mvc.perform(delete("/api/bookings/{id}", UUID.randomUUID()).with(csrf()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Reserva não encontrada."));
    }

    @Test
    void cancellingTwiceIs422WithTheLifecycleRuleAndReleasesTheDepositOnce() throws Exception {
        UUID id = bookedByMarta();
        mvc.perform(delete("/api/bookings/{id}", id).with(csrf()).header(AUTHORIZATION, MARTA_TOKEN)).andExpect(status().isOk());

        mvc.perform(delete("/api/bookings/{id}", id).with(csrf()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("RESERVATION_LIFECYCLE"))
                .andExpect(jsonPath("$.detail").value("Só é possível cancelar uma reserva confirmada que ainda não começou."));

        verify(deposit, org.mockito.Mockito.times(1)).release("sim_1");
    }

    @Test
    void cancellingAReservationThatAlreadyStartedIs422WithTheLifecycleRule() throws Exception {
        bookVehicle(MARTA_TOKEN).andExpect(status().isCreated());
        UUID id = reservations.findForGuest(marta.toString()).getFirst().id();

        mvc.perform(delete("/api/bookings/{id}", id).with(csrf()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("RESERVATION_LIFECYCLE"));
    }

    @Test
    void cancellingWithoutATokenIs401AndForStaffIs403() throws Exception {
        mvc.perform(delete("/api/bookings/{id}", UUID.randomUUID()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/bookings/{id}", UUID.randomUUID()).with(csrf()).with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden());
    }
}
