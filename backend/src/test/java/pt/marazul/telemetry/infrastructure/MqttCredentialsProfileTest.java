package pt.marazul.telemetry.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MqttCredentialsProfileTest {
    @Configuration
    static class Empty {
    }

    private static ConfigurableApplicationContext run(String profile, String... properties) {
        return new SpringApplicationBuilder(Empty.class).web(WebApplicationType.NONE)
                .profiles(profile).properties(properties).run();
    }

    @Test
    void devAndTestConnectWithoutCredentials() {
        try (var context = run("dev")) {
            assertThat(context.getEnvironment().getProperty("marazul.telemetry.username")).isEmpty();
        }
    }

    @Test
    void prodWithoutCredentialsFailsInsteadOfFallingBackToADefault() {
        try (var context = run("prod")) {
            assertThatThrownBy(() -> context.getEnvironment().getProperty("marazul.telemetry.username"))
                    .hasMessageContaining("MQTT_USER");
        }
    }

    @Test
    void prodTakesTheCredentialsFromTheEnvironment() {
        try (var context = run("prod", "MQTT_USER=backend", "MQTT_PASSWORD=segredo")) {
            assertThat(context.getEnvironment().getProperty("marazul.telemetry.username")).isEqualTo("backend");
            assertThat(context.getEnvironment().getProperty("marazul.telemetry.password")).isEqualTo("segredo");
        }
    }
}
