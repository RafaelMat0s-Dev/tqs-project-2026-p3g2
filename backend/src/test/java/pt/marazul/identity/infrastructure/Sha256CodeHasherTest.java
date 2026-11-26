package pt.marazul.identity.infrastructure;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Sha256CodeHasherTest {
    private final Sha256CodeHasher hasher = new Sha256CodeHasher();

    @Test
    void ignoresCaseSpacesAndHyphens() {
        assertThat(hasher.hash(" k7qm-3xpa ")).isEqualTo(hasher.hash("K7QM3XPA")).isEqualTo(hasher.hash("K7QM 3XPA"));
    }

    @Test
    void differentCodesGiveDifferentHashes() {
        assertThat(hasher.hash("K7QM-3XPA")).isNotEqualTo(hasher.hash("K7QM-3XPB"));
    }
}
