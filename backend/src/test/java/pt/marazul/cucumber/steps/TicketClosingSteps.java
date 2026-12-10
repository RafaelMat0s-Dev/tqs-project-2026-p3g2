package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.maintenance.application.TicketService;

import static org.assertj.core.api.Assertions.assertThat;

public class TicketClosingSteps {
    private final ApiSteps api;
    private final MaintenanceSteps maintenance;
    private final MutableClock clock;
    private final TicketService tickets;

    public TicketClosingSteps(ApiSteps api, MaintenanceSteps maintenance, MutableClock clock, TicketService tickets) {
        this.api = api;
        this.maintenance = maintenance;
        this.clock = clock;
        this.tickets = tickets;
    }

    @Quando("a Nídia fecha o bilhete da {string} às {string} com a descrição {string}")
    public void nidiaClosesTicket(String alias, String time, String resolution) {
        clock.set(MaintenanceSteps.at(time));
        api.autenticar(IdentitySteps.NIDIA_EMAIL, IdentitySteps.NIDIA_PASSWORD);
        api.envioOPedido("/api/tickets/" + maintenance.ticketId(alias) + "/close",
                "{\"resolution\":\"" + escape(resolution) + "\"}");
    }

    @Então("o bilhete fica fechado no prazo")
    public void closedOnTime() {
        assertClosed(true);
    }

    @Então("o bilhete fica fechado fora do prazo")
    public void closedLate() {
        assertClosed(false);
    }

    @Então("o bilhete da {string} continua aberto")
    public void stillOpen(String alias) {
        assertThat(tickets.listOpen()).extracting(t -> t.ticket().id()).contains(maintenance.ticketId(alias));
    }

    private void assertClosed(boolean onTime) {
        var json = api.lastResponse().jsonPath();
        assertThat(json.getString("state")).isEqualTo("CLOSED");
        assertThat(json.getBoolean("closedOnTime")).isEqualTo(onTime);
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
