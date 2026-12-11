package pt.marazul;

import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ApplicationIT {
    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Clock clock;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @Test
    void readinessProbeIsUp() {
        given().get("/actuator/health/readiness")
                .then().statusCode(200).body("status", equalTo("UP"));
    }

    @Test
    void flywayBaselineEnablesBtreeGist() {
        Integer extensions = jdbc.queryForObject(
                "select count(*) from pg_extension where extname = 'btree_gist'", Integer.class);
        assertThat(extensions).isEqualTo(1);
    }

    @Test
    void openApiDocumentListsTheApi() {
        given().get("/v3/api-docs")
                .then().statusCode(200).body("paths", hasKey("/api/bookings"));
    }

    @Test
    void prometheusMetricsAreExposed() {
        given().get("/actuator/prometheus")
                .then().statusCode(200).body(containsString("jvm_memory_used_bytes"));
    }

    @Test
    void clockRunsInTheOperatingZone() {
        assertThat(clock.getZone()).isEqualTo(ClockConfiguration.OPERATING_ZONE);
    }

    @Test
    void openApiDocumentsEveryOperationForDevelopers() {
        Map<String, Object> document = given().get("/v3/api-docs").then().statusCode(200).extract().jsonPath().getMap("");
        List<String> declaredTags = new ArrayList<>();
        for (Object tag : (List<?>) document.get("tags")) {
            Map<?, ?> declared = (Map<?, ?>) tag;
            if (declared.get("description") == null || declared.get("description").toString().isBlank()) {
                declaredTags.add("sem descrição: " + declared.get("name"));
            }
        }
        List<String> problems = new ArrayList<>(declaredTags);
        Map<?, ?> paths = (Map<?, ?>) document.get("paths");
        paths.forEach((path, methods) -> ((Map<?, ?>) methods).forEach((method, operation) -> {
            Map<?, ?> op = (Map<?, ?>) operation;
            String where = method.toString().toUpperCase() + " " + path;
            if (isBlank(op.get("summary"))) {
                problems.add(where + ": falta o resumo");
            }
            if (isBlank(op.get("description"))) {
                problems.add(where + ": falta a descrição");
            }
            if (op.get("tags") == null || ((List<?>) op.get("tags")).isEmpty()) {
                problems.add(where + ": falta a etiqueta");
            }
            Map<?, ?> responses = (Map<?, ?>) op.get("responses");
            responses.forEach((code, response) -> {
                if (isBlank(((Map<?, ?>) response).get("description"))) {
                    problems.add(where + ": a resposta " + code + " não tem descrição");
                }
            });
        }));
        assertThat(problems).as("operações da API sem documentação").isEmpty();
    }

    @Test
    void openApiDeclaresBothSecuritySchemesAndTheErrorConventions() {
        given().get("/v3/api-docs").then().statusCode(200)
                .body("components.securitySchemes", hasKey("staffSession"))
                .body("components.securitySchemes", hasKey("guestBearer"))
                .body("components.securitySchemes", hasKey("csrfToken"))
                .body("info.description", containsString("CSRF"))
                .body("info.description", containsString("cêntimos"));
    }

    @Test
    void openApiAsksForTheCsrfTokenOnlyOnOperationsThatChangeData() {
        given().get("/v3/api-docs").then().statusCode(200)
                .body("paths.'/api/bookings'.post.security.find { it.guestBearer != null }", hasKey("csrfToken"))
                .body("paths.'/api/auth/login'.post.security[0]", hasKey("csrfToken"))
                .body("paths.'/api/bookings/mine'.get.security.find { it.csrfToken != null }", equalTo(null));
    }

    private static boolean isBlank(Object value) {
        return value == null || value.toString().isBlank();
    }
}
