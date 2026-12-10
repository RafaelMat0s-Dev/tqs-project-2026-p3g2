package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.maintenance.application.TicketService;
import pt.marazul.maintenance.domain.Severity;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class TicketAssignmentSteps {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    private final ApiSteps api;
    private final AuthSteps auth;
    private final MaintenanceSteps maintenance;
    private final StaffAccountService accounts;
    private final TicketService tickets;
    private UUID clientManagerId;
    private UUID otherTechnicianId;
    private String nidiaBikeCode;

    public TicketAssignmentSteps(ApiSteps api, AuthSteps auth, MaintenanceSteps maintenance,
            StaffAccountService accounts, TicketService tickets) {
        this.api = api;
        this.auth = auth;
        this.maintenance = maintenance;
        this.accounts = accounts;
        this.tickets = tickets;
    }

    @Dado("existe uma conta ativa com o papel gestora do cliente")
    public void activeClientManager() {
        clientManagerId = createAccount(StaffRole.CLIENT_MANAGER).id();
    }

    @Dado("existe outro técnico ativo")
    public void otherActiveTechnician() {
        otherTechnicianId = createAccount(StaffRole.TECHNICIAN).id();
    }

    @Dado("um bilhete atribuído à Nídia e outro atribuído a outro técnico")
    public void ticketsForNidiaAndAnother() {
        UUID nidia = nidiaId();
        UUID other = createAccount(StaffRole.TECHNICIAN).id();
        nidiaBikeCode = openAndAssign("bicicleta-da-nidia", nidia);
        openAndAssign("bicicleta-do-outro", other);
    }

    @Quando("o Rui atribui o bilhete da {string} à Nídia")
    public void ruiAssignsToNidia(String alias) {
        assign(alias, nidiaId());
    }

    @Quando("o Rui atribui o bilhete da {string} à gestora do cliente")
    public void ruiAssignsToClientManager(String alias) {
        assign(alias, clientManagerId);
    }

    @Quando("a Nídia tenta atribuir o bilhete da {string} ao outro técnico")
    public void nidiaTriesToAssign(String alias) {
        api.autenticar(IdentitySteps.NIDIA_EMAIL, IdentitySteps.NIDIA_PASSWORD);
        api.envioUmPutPara("/api/tickets/" + maintenance.ticketId(alias) + "/assignee", body(otherTechnicianId));
    }

    @Quando("a Nídia consulta os seus bilhetes")
    public void nidiaListsHerTickets() {
        api.autenticar(IdentitySteps.NIDIA_EMAIL, IdentitySteps.NIDIA_PASSWORD);
        api.consulto("/api/tickets/mine");
    }

    @Então("só vê os bilhetes atribuídos a si")
    public void seesOnlyHerTickets() {
        List<String> codes = api.lastResponse().jsonPath().getList("vehicleCode");
        assertThat(codes).containsExactly(nidiaBikeCode);
    }

    private void assign(String alias, UUID technicianId) {
        Response response = given().cookie("XSRF-TOKEN", auth.csrfCookie())
                .cookie("marazul_session", auth.sessionCookie())
                .header(auth.csrfHeaderName(), auth.csrfToken())
                .contentType(ContentType.JSON).accept(ContentType.JSON).body(body(technicianId))
                .put("/api/tickets/{id}/assignee", maintenance.ticketId(alias));
        api.respondWith(response);
    }

    private String openAndAssign(String alias, UUID technicianId) {
        maintenance.availableBike(alias);
        String code = maintenance.code(alias);
        UUID ticketId = tickets.open(code, Severity.NORMAL, "Avaria de teste").id();
        tickets.assign(ticketId, technicianId);
        return code;
    }

    private UUID nidiaId() {
        return accounts.findActive(IdentitySteps.NIDIA_EMAIL).orElseThrow().id();
    }

    private StaffAccount createAccount(StaffRole role) {
        return accounts.create("conta-" + UUID.randomUUID() + "@marazul.test", "Conta de Teste", PASSWORD, role);
    }

    private static String body(UUID technicianId) {
        return "{\"technicianId\":\"" + technicianId + "\"}";
    }
}
