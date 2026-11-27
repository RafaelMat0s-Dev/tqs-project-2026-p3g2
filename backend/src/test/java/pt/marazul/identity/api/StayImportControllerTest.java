package pt.marazul.identity.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StayImportControllerTest {
    @Test
    void refusesABlankOrShortKey() {
        assertThatThrownBy(() -> new StayImportController(null, "")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new StayImportController(null, "   ")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new StayImportController(null, "x".repeat(15)))
                .isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> new StayImportController(null, "x".repeat(16))).doesNotThrowAnyException();
    }
}
