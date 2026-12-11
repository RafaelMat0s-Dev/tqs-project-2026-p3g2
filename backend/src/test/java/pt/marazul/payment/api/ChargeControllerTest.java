package pt.marazul.payment.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChargeController.class)
@Import(SecurityConfiguration.class)
class ChargeControllerTest {
    private static final String MARTA_TOKEN = "Bearer sessao-da-marta";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    PaymentFacade payments;

    @MockitoBean
    JwtService jwt;

    @MockitoBean
    GuestLoginService guestLogin;

    @MockitoBean
    StaffAccountService staffAccounts;

    private final UUID marta = UUID.randomUUID();
    private final UUID pedro = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(guestLogin.session("sessao-da-marta"))
                .thenReturn(Optional.of(new GuestSession(marta, "Marta", Instant.parse("2999-01-01T00:00:00Z"))));
    }

    @Test
    void returnsOwnChargesForAuthenticatedGuest() throws Exception {
        UUID tripId = UUID.randomUUID();
        TripChargeView charge = new TripChargeView(tripId, Instant.parse("2026-12-08T09:00:00Z"),
                Instant.parse("2026-12-08T19:00:00Z"), 5600, 2500, 2500, 0, 3100,
                TripChargeView.Status.PENDING, 3100, 1, false);
        when(payments.chargesOf(marta.toString())).thenReturn(new GuestChargesView(List.of(charge), 3100));

        mvc.perform(get("/api/charges").header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingCents").value(3100))
                .andExpect(jsonPath("$.charges[0].tripId").value(tripId.toString()))
                .andExpect(jsonPath("$.charges[0].status").value("PENDING"));
    }

    @Test
    void requestingAnotherGuestsChargesIsForbidden() throws Exception {
        mvc.perform(get("/api/charges").param("guestId", pedro.toString()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));

        mvc.perform(get("/api/charges/{guestId}", pedro).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));
    }

    @Test
    void requiresGuestSession() throws Exception {
        mvc.perform(get("/api/charges")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/charges").with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden());
    }
}
