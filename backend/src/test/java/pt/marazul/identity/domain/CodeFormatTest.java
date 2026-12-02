package pt.marazul.identity.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodeFormatTest {
    @Test
    void formatsAsTwoGroupsOfFour() {
        assertThat(CodeFormat.format("K7QM3XPA".toCharArray())).isEqualTo("K7QM-3XPA");
    }

    @Test
    void rejectsAWrongLength() {
        assertThatThrownBy(() -> CodeFormat.format("ABC".toCharArray())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void alphabetHasNoAmbiguousCharacters() {
        assertThat(CodeFormat.ALPHABET).doesNotContain("0", "O", "1", "I", "L").hasSize(31);
    }
}
