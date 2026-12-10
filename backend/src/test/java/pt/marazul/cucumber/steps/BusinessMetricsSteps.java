package pt.marazul.cucumber.steps;

import io.cucumber.java.After;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

public class BusinessMetricsSteps {
    private static final String GUEST = "business-metrics-steps";

    private static final String TICKET_VEHICLE_CODE = "business-metrics-tickets";

    private final JdbcTemplate jdbc;
    private final ApiSteps api;

    public BusinessMetricsSteps(JdbcTemplate jdbc, ApiSteps api) {
        this.jdbc = jdbc;
        this.api = api;
    }

    // Numa só instrução: as viagens ficam espalhadas pelos dias do período, à hora de almoço de Lisboa (UTC no inverno).
    @Dado("{int} viagens iniciadas entre {word} e {word}")
    public void viagens(int count, String from, String to) {
        jdbc.update("""
                INSERT INTO trip_trip (id, reservation_id, vehicle_id, vehicle_code, guest_id, started_at, origin_hub_code)
                SELECT gen_random_uuid(), gen_random_uuid(), gen_random_uuid(), 'B-17', ?,
                       ((?::date + (g % (?::date - ?::date + 1))::int) + time '12:00') AT TIME ZONE 'Europe/Lisbon',
                       'Hotel Alvina Mar'
                FROM generate_series(1, ?) AS g""", GUEST, from, to, from, count);
    }

    // Fechados a 15 de janeiro às 12h00 de Lisboa; o prazo é às 16h00 (no prazo) ou às 10h00 (fora do prazo).
    @Dado("um mês com {int} bilhetes fechados, {int} no prazo")
    public void bilhetesFechados(int closed, int onTime) {
        jdbc.update("""
                INSERT INTO maintenance_ticket (id, vehicle_id, vehicle_code, severity, description, state,
                                                opened_at, deadline, closed_at, resolution)
                SELECT gen_random_uuid(), gen_random_uuid(), ?, 'NORMAL', 'Avaria de teste', 'CLOSED',
                       TIMESTAMP '2026-01-15 08:00' AT TIME ZONE 'Europe/Lisbon',
                       (TIMESTAMP '2026-01-15' + CASE WHEN g <= ? THEN time '16:00' ELSE time '10:00' END)
                           AT TIME ZONE 'Europe/Lisbon',
                       TIMESTAMP '2026-01-15 12:00' AT TIME ZONE 'Europe/Lisbon',
                       'Resolvido nos indicadores'
                FROM generate_series(1, ?) AS g""", TICKET_VEHICLE_CODE, onTime, closed);
    }

    @Então("a resposta só tem as chaves agregadas {string}")
    public void soChaves(String keys) {
        Set<String> expected = Arrays.stream(keys.split(",")).map(String::trim).collect(Collectors.toSet());
        assertThat(api.lastResponse().jsonPath().getMap("$").keySet()).isEqualTo(expected);
    }

    @After
    public void removerViagens() {
        jdbc.update("DELETE FROM trip_trip WHERE guest_id = ?", GUEST);
        jdbc.update("DELETE FROM maintenance_ticket WHERE vehicle_code = ?", TICKET_VEHICLE_CODE);
    }
}
