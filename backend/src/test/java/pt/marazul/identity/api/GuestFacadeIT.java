package pt.marazul.identity.api;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.identity.application.GuestNotFound;
import pt.marazul.identity.domain.IdentityRuleViolation;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pt.marazul.identity.api.StaysTestSupport.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, FixedClockConfiguration.class})
class GuestFacadeIT {
    @LocalServerPort
    int port;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    GuestFacade facade;

    @Autowired
    JdbcTemplate jdbc;

    StaffSession admin;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        admin = StaffSession.login(accounts, StaffRole.ADMINISTRATOR);
    }

    private UUID guestId(String externalRef, String ref) {
        return jdbc.queryForObject("select g.id from identity_guest g join identity_stay s on s.id = g.stay_id "
                + "where s.external_ref = ? and g.ref = ?", UUID.class, externalRef, ref);
    }

    @Test
    void br13AndBr14AreEnforced() {
        String ref = uniqueRef();
        Response imported = admin.post(body(stay(ref, checkIn(), checkOut(),
                occupant("marta", yearsAgo(35, 0), false), occupant("duarte", yearsAgo(16, 1), false),
                occupant("ines", yearsAgo(12, 0), false))));
        imported.then().statusCode(200);
        Instant start = NOW.plus(1, ChronoUnit.HOURS);
        UUID marta = guestId(ref, "marta");
        UUID duarte = guestId(ref, "duarte");
        UUID ines = guestId(ref, "ines");

        assertThatCode(() -> facade.assertCanReserve(marta, start)).doesNotThrowAnyException();
        assertThatThrownBy(() -> facade.assertCanReserve(duarte, start)).isInstanceOf(IdentityRuleViolation.class);
        assertThatThrownBy(() -> facade.assertCanReserve(ines, start)).isInstanceOf(IdentityRuleViolation.class);
        assertThatThrownBy(() -> facade.assertCanReserve(marta, NOW.plus(30, ChronoUnit.DAYS)))
                .isInstanceOf(IdentityRuleViolation.class)
                .satisfies(e -> assertThat(((IdentityRuleViolation) e).rule()).isEqualTo("BR13"));
        assertThatThrownBy(() -> facade.assertCanReserve(UUID.randomUUID(), start)).isInstanceOf(GuestNotFound.class);

        String token = login(codeOf(imported, "marta"));
        asGuest(token).post("/api/guests/" + duarte + "/authorization")
                .then().statusCode(200);
        assertThatCode(() -> facade.assertCanReserve(duarte, start)).doesNotThrowAnyException();
    }
}
