package pt.marazul.identity.infrastructure;

import org.junit.jupiter.api.Test;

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
}
