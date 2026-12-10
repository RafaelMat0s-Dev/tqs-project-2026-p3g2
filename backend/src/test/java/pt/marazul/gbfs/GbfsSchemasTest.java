package pt.marazul.gbfs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.support.GbfsSchemas;

import static org.assertj.core.api.Assertions.assertThat;

class GbfsSchemasTest {
    private static final String VALID_STATUS = """
            {"last_updated":"2026-12-08T10:00:00Z","ttl":0,"version":"3.0","data":{"stations":[
              {"station_id":"sao-bras","num_vehicles_available":9,"num_docks_available":3,
               "is_installed":true,"is_renting":true,"is_returning":true,"last_reported":"2026-12-08T10:00:00Z"}]}}""";

    @Test
    void aValidFeedHasNoErrors() {
        assertThat(GbfsSchemas.errors("station_status", VALID_STATUS)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"num_vehicles_available\":9,",
            "\"is_renting\":true,",
            ",\"last_reported\":\"2026-12-08T10:00:00Z\""})
    void aFeedWithoutARequiredFieldIsRejected(String removed) {
        assertThat(GbfsSchemas.errors("station_status", VALID_STATUS.replace(removed, ""))).isNotEmpty();
    }

    @Test
    void aDateThatIsNotRfc3339IsRejected() {
        String wrong = VALID_STATUS.replace("\"last_reported\":\"2026-12-08T10:00:00Z\"",
                "\"last_reported\":\"08/12/2026 10:00\"");

        assertThat(GbfsSchemas.errors("station_status", wrong)).isNotEmpty();
    }
}
