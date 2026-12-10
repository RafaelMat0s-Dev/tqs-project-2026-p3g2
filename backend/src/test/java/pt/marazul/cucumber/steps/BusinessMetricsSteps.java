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

    @Então("a resposta só tem as chaves agregadas {string}")
    public void soChaves(String keys) {
        Set<String> expected = Arrays.stream(keys.split(",")).map(String::trim).collect(Collectors.toSet());
        assertThat(api.lastResponse().jsonPath().getMap("$").keySet()).isEqualTo(expected);
    }

    @After
    public void removerViagens() {
        jdbc.update("DELETE FROM trip_trip WHERE guest_id = ?", GUEST);
    }
}
