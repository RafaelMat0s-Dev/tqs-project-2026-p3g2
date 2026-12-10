package pt.marazul.maintenance.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TicketApiIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    @Autowired
    MockMvc mvc;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    FleetApi fleet;

    @Autowired
    ReservationRepository reservations;

    @Autowired
    Clock clock;

    private Cookie coordinatorSession() throws Exception {
        String email = "coordinator-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, "Rui Sampaio", PASSWORD, StaffRole.COORDINATOR);
        MvcResult login = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(IdentityController.AUTH_COOKIE))
                .andReturn();
        return login.getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    private VehicleView registerFresh() {
        for (int attempt = 0; attempt < 50; attempt++) {
            String code = "B-" + ThreadLocalRandom.current().nextInt(100, 1000);
            try {
                return fleet.register(code, "E_BIKE", "sao-bras");
            } catch (BusinessRuleConflict taken) {
                continue;
            }
        }
        throw new AssertionError("sem código B-xxx livre");
    }

    private static String body(String code) {
        return "{\"vehicleCode\":\"" + code + "\",\"severity\":\"CRITICAL\",\"description\":\"Travão solto\"}";
    }

    @Test
    void openThenListTakesTheBikeOutOfService() throws Exception {
        Cookie coordinator = coordinatorSession();
        VehicleView bike = registerFresh();
        fleet.activate(bike.id());

        mvc.perform(post("/api/tickets").with(csrf()).cookie(coordinator).contentType(MediaType.APPLICATION_JSON)
                        .content(body(bike.code())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vehicleCode").value(bike.code()))
                .andExpect(jsonPath("$.state").value("OPEN"))
                .andExpect(jsonPath("$.overdue").value(false));

        mvc.perform(get("/api/tickets").cookie(coordinator)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.vehicleCode=='" + bike.code() + "')].severity").value("CRITICAL"));
        assertThat(fleet.findById(bike.id()).orElseThrow().status()).isEqualTo(VehicleView.Status.MAINTENANCE);
    }

    @Test
    void aBikeHeldForPickupLosesItsReservationAndGoesToMaintenance() throws Exception {
        Cookie coordinator = coordinatorSession();
        VehicleView bike = registerFresh();
        fleet.activate(bike.id());
        fleet.markReserved(bike.id());
        Reservation marta = reservations.insert(Reservation.immediate(UUID.randomUUID(), bike.id(),
                "marta-" + UUID.randomUUID(), clock.instant().minusSeconds(60), Duration.ofMinutes(15),
                Duration.ofMinutes(240), 2500, 1).withAuthorization("sim_levantamento"));

        mvc.perform(post("/api/tickets").with(csrf()).cookie(coordinator).contentType(MediaType.APPLICATION_JSON)
                        .content(body(bike.code())))
                .andExpect(status().isCreated());

        assertThat(reservations.findById(marta.id())).hasValueSatisfying(
                reservation -> assertThat(reservation.status()).isEqualTo(Reservation.Status.CANCELLED));
        assertThat(fleet.findById(bike.id()).orElseThrow().status()).isEqualTo(VehicleView.Status.MAINTENANCE);
    }

    @Test
    void retiredBikeIsRefusedAndNoTicketIsLeft() throws Exception {
        Cookie coordinator = coordinatorSession();
        VehicleView bike = registerFresh();
        fleet.retire(bike.id());

        mvc.perform(post("/api/tickets").with(csrf()).cookie(coordinator).contentType(MediaType.APPLICATION_JSON)
                        .content(body(bike.code())))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(get("/api/tickets").cookie(coordinator)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.vehicleCode=='" + bike.code() + "')]").isEmpty());
    }

    private Cookie sessionOf(String email, String name, StaffRole role) throws Exception {
        accounts.create(email, name, PASSWORD, role);
        MvcResult login = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return login.getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    private String openTicket(Cookie coordinator) throws Exception {
        VehicleView bike = registerFresh();
        fleet.activate(bike.id());
        MvcResult created = mvc.perform(post("/api/tickets").with(csrf()).cookie(coordinator)
                        .contentType(MediaType.APPLICATION_JSON).content(body(bike.code())))
                .andExpect(status().isCreated()).andReturn();
        return com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
    }

    private String technicianIdOf(Cookie coordinator, String name) throws Exception {
        MvcResult technicians = mvc.perform(get("/api/tickets/technicians").cookie(coordinator))
                .andExpect(status().isOk()).andReturn();
        java.util.List<String> ids = com.jayway.jsonpath.JsonPath.read(technicians.getResponse().getContentAsString(),
                "$[?(@.name=='" + name + "')].id");
        return ids.get(0);
    }

    @Test
    void assignedTicketShowsUpInTheTechniciansList() throws Exception {
        Cookie coordinator = coordinatorSession();
        String suffix = String.valueOf(System.nanoTime());
        String name = "Nídia Tavares " + suffix;
        Cookie technician = sessionOf("nidia-" + suffix + "@marazul.test", name, StaffRole.TECHNICIAN);
        String assigned = openTicket(coordinator);
        openTicket(coordinator);

        mvc.perform(put("/api/tickets/" + assigned + "/assignee").with(csrf()).cookie(coordinator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"technicianId\":\"" + technicianIdOf(coordinator, name) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.name").value(name));

        mvc.perform(get("/api/tickets/mine").cookie(technician)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(assigned))
                .andExpect(jsonPath("$[0].assignee.name").value(name));
    }

    @Test
    void assigningToAClientManagerIs422() throws Exception {
        Cookie coordinator = coordinatorSession();
        String suffix = String.valueOf(System.nanoTime());
        UUID managerId = accounts.create("gestor-" + suffix + "@marazul.test", "Rui Sampaio", PASSWORD,
                StaffRole.CLIENT_MANAGER).id();
        String ticketId = openTicket(coordinator);

        mvc.perform(put("/api/tickets/" + ticketId + "/assignee").with(csrf()).cookie(coordinator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"technicianId\":\"" + managerId + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("ASSIGNEE_NOT_TECHNICIAN"));
    }
}
