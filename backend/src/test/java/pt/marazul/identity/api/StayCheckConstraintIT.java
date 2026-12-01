package pt.marazul.identity.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.support.TestcontainersConfiguration;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class StayCheckConstraintIT {
    private static final String INSERT = "insert into identity_stay (id, external_ref, check_in, check_out) values (?, ?, ?, ?)";

    @Autowired
    JdbcTemplate jdbc;

    private int insert(Instant checkIn, Instant checkOut) {
        return jdbc.update(INSERT, UUID.randomUUID(), "CK-" + UUID.randomUUID(),
                Timestamp.from(checkIn), Timestamp.from(checkOut));
    }

    @Test
    void theDatabaseRejectsACheckOutBeforeTheCheckIn() {
        Instant checkIn = Instant.parse("2026-12-05T11:00:00Z");

        assertThatThrownBy(() -> insert(checkIn, checkIn.minusSeconds(1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theDatabaseAcceptsACheckOutEqualToTheCheckIn() {
        Instant moment = Instant.parse("2026-12-05T11:00:00Z");

        assertThatCode(() -> assertThat(insert(moment, moment)).isEqualTo(1)).doesNotThrowAnyException();
    }
}
