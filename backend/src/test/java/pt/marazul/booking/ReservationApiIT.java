package pt.marazul.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.application.MinorAuthorizationService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.domain.Stay;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.FleetFixtures;
import pt.marazul.support.TestcontainersConfiguration;

/** POST e GET /api/bookings de ponta a ponta: sessão real do hóspede, PostgreSQL real, relógio fixo no passado. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ReservationApiIT.FixedTime.class})
class ReservationApiIT {
    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final String STAFF_PASSWORD = "uma-palavra-passe-segura";
    private static final AtomicInteger ORIGINS = new AtomicInteger();

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ClockConfiguration.OPERATING_ZONE);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired FleetApi fleet;
    @Autowired ContractFacade contracts;
    @Autowired ApplicationEventPublisher events;
    @Autowired GuestDirectory directory;
    @Autowired CodeHasher hasher;
    @Autowired MinorAuthorizationService minorAuthorization;
    @Autowired StaffAccountService accounts;
    @Autowired JdbcTemplate jdbc;

    private record TestGuest(UUID id, String code, Stay stay) { }

    private TestGuest guest(String name, LocalDate birthDate, Stay stay) {
        String code = "CODE-" + UUID.randomUUID();
        UUID id = UUID.randomUUID();
        directory.save(new Guest(id, stay.id(), name.toLowerCase() + "-" + id, name, birthDate, hasher.hash(code), null, null));
        return new TestGuest(id, code, stay);
    }

    private Stay newStay() {
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)));
        directory.save(stay);
        return stay;
    }

    private TestGuest marta() {
        return guest("Marta", LocalDate.of(1990, 4, 12), newStay());
    }

    private String bearer(TestGuest guest) throws Exception {
        MvcResult login = mvc.perform(post("/api/auth/guest").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", "198.51.100." + ORIGINS.incrementAndGet())
                        .content("{\"code\":\"" + guest.code() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        String token = com.jayway.jsonpath.JsonPath.read(login.getResponse().getContentAsString(), "$.token");
        return "Bearer " + token;
    }

    private ResultActions book(String bearer, UUID vehicleId, String paymentMethod) throws Exception {
        String body = paymentMethod == null ? "{\"vehicleId\":\"%s\"}".formatted(vehicleId)
                : "{\"vehicleId\":\"%s\",\"paymentMethod\":\"%s\"}".formatted(vehicleId, paymentMethod);
        var request = post("/api/bookings").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(bearer == null ? request : request.header(AUTHORIZATION, bearer));
    }

    private UUID availableBike() {
        return FleetFixtures.availableVehicle(fleet, events, 80);
    }

    private VehicleView.Status statusInFleet(UUID vehicleId) {
        return fleet.findById(vehicleId).orElseThrow().status();
    }

    private int reservationRowsOf(UUID guestId) {
        return jdbc.queryForObject("select count(*) from booking_reservation where guest_id = ?", Integer.class, guestId.toString());
    }

    private String coordinatorCookieValue() throws Exception {
        String email = "rui-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, "Rui Sampaio", STAFF_PASSWORD, StaffRole.COORDINATOR);
        MvcResult login = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + STAFF_PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return login.getResponse().getCookie(IdentityController.AUTH_COOKIE).getValue();
    }

    @Test
    void c1MartaReservesB17WithA25EuroDepositAnd15MinutesToPickUp() throws Exception {
        TestGuest marta = marta();
        UUID bike = availableBike();

        book(bearer(marta), bike, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.vehicleId").value(bike.toString()))
                .andExpect(jsonPath("$.vehicleCode").value(fleet.findById(bike).orElseThrow().code()))
                .andExpect(jsonPath("$.startsAt").value("2026-06-15T12:00:00Z"))
                .andExpect(jsonPath("$.expiresAt").value("2026-06-15T12:15:00Z"))
                .andExpect(jsonPath("$.endsAt").value("2026-06-15T16:00:00Z"))
                .andExpect(jsonPath("$.depositCents").value(2500));

        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.RESERVED);
        assertThat(reservationRowsOf(marta.id())).isEqualTo(1);
    }

    @Test
    void theExpiryWindowIs15MinutesAfterTheStart() throws Exception {
        TestGuest marta = marta();
        MvcResult created = book(bearer(marta), availableBike(), null).andExpect(status().isCreated()).andReturn();

        String body = created.getResponse().getContentAsString();
        Instant startsAt = Instant.parse(com.jayway.jsonpath.JsonPath.read(body, "$.startsAt"));
        Instant expiresAt = Instant.parse(com.jayway.jsonpath.JsonPath.read(body, "$.expiresAt"));
        assertThat(Duration.between(startsAt, expiresAt)).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void withoutATokenTheAnswerIs401AndNothingIsSaved() throws Exception {
        UUID bike = availableBike();

        book(null, bike, null)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void aCoordinatorGets403AndNothingIsSaved() throws Exception {
        UUID bike = availableBike();

        mvc.perform(post("/api/bookings").with(csrf()).cookie(new jakarta.servlet.http.Cookie(IdentityController.AUTH_COOKIE, coordinatorCookieValue()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"vehicleId\":\"%s\"}".formatted(bike)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void c2ASecondReservationByTheSameGuestIs422WithBr8() throws Exception {
        String token = bearer(marta());
        book(token, availableBike(), null).andExpect(status().isCreated());
        UUID second = availableBike();

        book(token, second, null).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("BR8"));

        assertThat(statusInFleet(second)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void c4ADeclinedCardIs422WithBr9AndLeavesNoRowAndTheBikeAvailable() throws Exception {
        TestGuest marta = marta();
        UUID bike = availableBike();

        book(bearer(marta), bike, "tok_chargeDeclined")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("BR9"));

        assertThat(reservationRowsOf(marta.id())).isZero();
        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void aBikeThatWentToMaintenanceIs422WithBr1AndNoReservation() throws Exception {
        TestGuest marta = marta();
        UUID bike = availableBike();
        fleet.sendToMaintenance(bike);

        book(bearer(marta), bike, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("BR1"));

        assertThat(reservationRowsOf(marta.id())).isZero();
        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.MAINTENANCE);
    }

    @Test
    void c3AGuestOneDayShortOf16WithoutAuthorizationIs422WithBr14() throws Exception {
        TestGuest ines = guest("Inês", LocalDate.of(2010, 6, 16), newStay());
        UUID bike = availableBike();

        book(bearer(ines), bike, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("BR14"));

        assertThat(reservationRowsOf(ines.id())).isZero();
        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void c3Duarte16YearsOldWithAnAdultAuthorizationReserves() throws Exception {
        Stay stay = newStay();
        TestGuest adult = guest("Marta", LocalDate.of(1990, 4, 12), stay);
        TestGuest duarte = guest("Duarte", LocalDate.of(2010, 6, 15), stay);
        minorAuthorization.authorize(adult.id(), duarte.id());
        UUID bike = availableBike();

        book(bearer(duarte), bike, null).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("RESERVED"));

        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.RESERVED);
    }

    @Test
    void theOwnerReadsHerReservationAndAnotherGuestGets404() throws Exception {
        String martaToken = bearer(marta());
        String ruiToken = bearer(guest("Rui", LocalDate.of(1985, 1, 30), newStay()));
        UUID bike = availableBike();
        MvcResult created = book(martaToken, bike, null).andExpect(status().isCreated()).andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/bookings/{id}", id).header(AUTHORIZATION, martaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.vehicleId").value(bike.toString()))
                .andExpect(jsonPath("$.status").value("RESERVED"));
        mvc.perform(get("/api/bookings/{id}", id).header(AUTHORIZATION, ruiToken))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Reserva não encontrada."));
    }

    @Test
    void theGuestReadsTheDepositOfTheContractInForce() throws Exception {
        mvc.perform(get("/api/bookings/terms").header(AUTHORIZATION, bearer(marta())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depositCents").value(contracts.current().depositCents()));
    }
}
