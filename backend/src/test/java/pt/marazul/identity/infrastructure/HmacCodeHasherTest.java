package pt.marazul.identity.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HmacCodeHasherTest {
    private static final String PEPPER = "test-pepper-with-at-least-32-bytes-long";
    private final HmacCodeHasher hasher = new HmacCodeHasher(PEPPER);

    @Test
    void ignoresCaseSpacesAndHyphens() {
        assertThat(hasher.hash(" k7qm-3xpa ")).isEqualTo(hasher.hash("K7QM3XPA")).isEqualTo(hasher.hash("K7QM 3XPA"));
    }

    @Test
    void differentCodesGiveDifferentHashes() {
        assertThat(hasher.hash("K7QM-3XPA")).isNotEqualTo(hasher.hash("K7QM-3XPB"));
    }

    @Test
    void thePepperChangesTheHash() {
        assertThat(new HmacCodeHasher("another-pepper-with-at-least-32-bytes").hash("K7QM-3XPA"))
                .isNotEqualTo(hasher.hash("K7QM-3XPA")).hasSize(64);
    }

    @Test
    void refusesAShortPepper() {
        assertThatThrownBy(() -> new HmacCodeHasher("curto")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new HmacCodeHasher("x".repeat(31))).isInstanceOf(IllegalStateException.class);
        new HmacCodeHasher("x".repeat(32));
    }

    @Test
    void blankPepperGivesARandomOnePerInstance() {
        var first = new HmacCodeHasher("");
        var second = new HmacCodeHasher("   ");

        assertThat(first.hash("K7QM-3XPA")).hasSize(64).isEqualTo(first.hash("k7qm3xpa"))
                .isNotEqualTo(second.hash("K7QM-3XPA"));
    }

    @Test
    void blankPepperIsRefusedWhenTheProdProfileIsActive() {
        var environment = new MockEnvironment();
        environment.setActiveProfiles("prod");

        assertThatThrownBy(() -> new HmacCodeHasher("", environment)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CODE_PEPPER");
        assertThat(new HmacCodeHasher(PEPPER, environment).hash("A")).hasSize(64);
    }

    @Test
    void blankPepperIsAcceptedOutsideProd() {
        assertThat(new HmacCodeHasher("", new MockEnvironment()).hash("A")).hasSize(64);
    }
}
