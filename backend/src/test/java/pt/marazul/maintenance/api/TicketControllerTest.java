package pt.marazul.maintenance.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.maintenance.application.ListedTicket;
import pt.marazul.maintenance.application.TicketNotFound;
import pt.marazul.maintenance.application.TicketService;
import pt.marazul.maintenance.application.TicketVehicleNotFound;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Technician;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.maintenance.domain.TicketState;
import pt.marazul.shared.api.ApiExceptionHandler;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.shared.domain.BusinessRuleViolation;

@WebMvcTest(TicketController.class)
@Import({SecurityConfiguration.class, ApiExceptionHandler.class})
@WithMockUser(roles = "COORDINATOR")
class TicketControllerTest {
    private static final UUID ID = UUID.fromString("0b1c2d3e-0000-4000-8000-000000000017");
    private static final Instant OPENED = Instant.parse("2026-12-08T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-08T14:00:00Z");
    private static final String BODY = "{\"vehicleCode\":\"B-17\",\"severity\":\"CRITICAL\",\"description\":\"Travão solto\"}";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    TicketService tickets;

    @MockitoBean
    JwtService jwt;

    @MockitoBean
    StaffAccountService staffAccounts;

    @MockitoBean
    GuestLoginService guestLogin;

    private static Ticket ticket() {
        return new Ticket(ID, UUID.randomUUID(), "B-17", Severity.CRITICAL, "Travão solto", OPENED, DEADLINE,
                TicketState.OPEN, null, null, null);
    }

    private ResultActions open(String body) throws Exception {
        return mvc.perform(post("/api/tickets").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void opensATicket() throws Exception {
        when(tickets.open("B-17", Severity.CRITICAL, "Travão solto")).thenReturn(ticket());

        open(BODY).andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tickets/" + ID))
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.vehicleCode").value("B-17"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.description").value("Travão solto"))
                .andExpect(jsonPath("$.openedAt").value("2026-12-08T10:00:00Z"))
                .andExpect(jsonPath("$.deadline").value("2026-12-08T14:00:00Z"))
                .andExpect(jsonPath("$.state").value("OPEN"))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void unknownBikeIs404() throws Exception {
        when(tickets.open(any(), any(), any())).thenThrow(new TicketVehicleNotFound("B-17"));

        open(BODY).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Bicicleta não encontrada"))
                .andExpect(jsonPath("$.instance").value("/api/tickets"));
    }

    @Test
    void alreadyOpenIs409() throws Exception {
        when(tickets.open(any(), any(), any()))
                .thenThrow(new BusinessRuleConflict("TICKET_ALREADY_OPEN", "A bicicleta B-17 já tem um bilhete aberto."));

        open(BODY).andExpect(status().isConflict())
                .andExpect(jsonPath("$.rule").value("TICKET_ALREADY_OPEN"));
    }

    @Test
    void retiredBikeIs422() throws Exception {
        when(tickets.open(any(), any(), any()))
                .thenThrow(new BusinessRuleViolation("VEHICLE_LIFECYCLE", "Transição inválida: Abatida → Manutenção"));

        open(BODY).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("VEHICLE_LIFECYCLE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"vehicleCode\":\"B-17\",\"severity\":\"URGENT\",\"description\":\"Travão solto\"}",
            "{\"vehicleCode\":\"b-17\",\"severity\":\"CRITICAL\",\"description\":\"Travão solto\"}",
            "{\"vehicleCode\":\"B-17\",\"severity\":\"CRITICAL\",\"description\":\"  \"}"})
    void invalidBodyIs400(String body) throws Exception {
        open(body).andExpect(status().isBadRequest());

        verifyNoInteractions(tickets);
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void technicianCannotOpen() throws Exception {
        open(BODY).andExpect(status().isForbidden());

        verifyNoInteractions(tickets);
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void technicianCannotListAllTickets() throws Exception {
        mvc.perform(get("/api/tickets")).andExpect(status().isForbidden());

        verifyNoInteractions(tickets);
    }

    private static final Technician NIDIA = new Technician(UUID.fromString("0b1c2d3e-0000-4000-8000-0000000000a1"),
            "Nídia Tavares");
    private static final String ASSIGN_BODY = "{\"technicianId\":\"" + NIDIA.id() + "\"}";

    private ResultActions assign(String body) throws Exception {
        return mvc.perform(put("/api/tickets/" + ID + "/assignee").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void assignsATicket() throws Exception {
        when(tickets.assign(ID, NIDIA.id())).thenReturn(new ListedTicket(ticket().assignTo(NIDIA), false));

        assign(ASSIGN_BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.assignee.id").value(NIDIA.id().toString()))
                .andExpect(jsonPath("$.assignee.name").value("Nídia Tavares"));
    }

    @Test
    void assignWithoutTechnicianIdIs400() throws Exception {
        assign("{}").andExpect(status().isBadRequest());

        verifyNoInteractions(tickets);
    }

    @Test
    void assignUnknownTicketIs404() throws Exception {
        when(tickets.assign(any(), any())).thenThrow(new TicketNotFound(ID));

        assign(ASSIGN_BODY).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Bilhete não encontrado"));
    }

    @Test
    void assignToNonTechnicianIs422() throws Exception {
        when(tickets.assign(any(), any())).thenThrow(new BusinessRuleViolation("ASSIGNEE_NOT_TECHNICIAN",
                "Só se pode atribuir um bilhete a um técnico ativo."));

        assign(ASSIGN_BODY).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("ASSIGNEE_NOT_TECHNICIAN"));
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void technicianCannotAssign() throws Exception {
        assign(ASSIGN_BODY).andExpect(status().isForbidden());

        verifyNoInteractions(tickets);
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void clientManagerCannotAssign() throws Exception {
        assign(ASSIGN_BODY).andExpect(status().isForbidden());

        verifyNoInteractions(tickets);
    }

    @Test
    void listsTechniciansForTheCoordinator() throws Exception {
        when(tickets.technicians()).thenReturn(List.of(NIDIA));

        mvc.perform(get("/api/tickets/technicians")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(NIDIA.id().toString()))
                .andExpect(jsonPath("$[0].name").value("Nídia Tavares"));
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void technicianCannotListTechnicians() throws Exception {
        mvc.perform(get("/api/tickets/technicians")).andExpect(status().isForbidden());

        verifyNoInteractions(tickets);
    }

    @Test
    @WithMockUser(username = "nidia@marazul.test", roles = "TECHNICIAN")
    void technicianSeesOwnTickets() throws Exception {
        when(tickets.listMine("nidia@marazul.test"))
                .thenReturn(List.of(new ListedTicket(ticket().assignTo(NIDIA), true)));

        mvc.perform(get("/api/tickets/mine")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].assignee.name").value("Nídia Tavares"))
                .andExpect(jsonPath("$[0].overdue").value(true));

        verify(tickets).listMine("nidia@marazul.test");
    }

    @Test
    void coordinatorCannotUseMine() throws Exception {
        mvc.perform(get("/api/tickets/mine")).andExpect(status().isForbidden());

        verifyNoInteractions(tickets);
    }

    private static final Instant CLOSED_AT = Instant.parse("2026-12-08T13:00:00Z");

    private ResultActions close(String body) throws Exception {
        return mvc.perform(post("/api/tickets/" + ID + "/close").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @WithMockUser(username = "nidia@marazul.test", roles = "TECHNICIAN")
    void technicianClosesATicket() throws Exception {
        when(tickets.close(ID, "nidia@marazul.test", "Travão ajustado"))
                .thenReturn(ticket().assignTo(NIDIA).close("Travão ajustado", CLOSED_AT));

        close("{\"resolution\":\"Travão ajustado\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.state").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").value("2026-12-08T13:00:00Z"))
                .andExpect(jsonPath("$.resolution").value("Travão ajustado"))
                .andExpect(jsonPath("$.closedOnTime").value(true))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    @WithMockUser(username = "nidia@marazul.test", roles = "TECHNICIAN")
    void closingALateTicketReportsNotOnTime() throws Exception {
        when(tickets.close(any(), any(), any()))
                .thenReturn(ticket().assignTo(NIDIA).close("Feito", DEADLINE.plusSeconds(60)));

        close("{\"resolution\":\"Feito\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.closedOnTime").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"resolution\":\"\"}", "{\"resolution\":\"   \"}", "{}"})
    @WithMockUser(roles = "TECHNICIAN")
    void closeWithBlankResolutionIs400(String body) throws Exception {
        close(body).andExpect(status().isBadRequest());

        verifyNoInteractions(tickets);
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void closeWithResolutionOf501CharactersIs400() throws Exception {
        close("{\"resolution\":\"" + "x".repeat(501) + "\"}").andExpect(status().isBadRequest());

        verifyNoInteractions(tickets);
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void closeNotFoundIs404() throws Exception {
        when(tickets.close(any(), any(), any())).thenThrow(new TicketNotFound(ID));

        close("{\"resolution\":\"Feito\"}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Bilhete não encontrado"));
    }

    @Test
    void coordinatorCannotClose() throws Exception {
        close("{\"resolution\":\"Feito\"}").andExpect(status().isForbidden());

        verifyNoInteractions(tickets);
    }

    @Test
    @WithAnonymousUser
    void anonymousIs401() throws Exception {
        mvc.perform(get("/api/tickets")).andExpect(status().isUnauthorized());

        verifyNoInteractions(tickets);
    }
}
