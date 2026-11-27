package pt.marazul.identity.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.identity.domain.CodeFormat;

import static org.assertj.core.api.Assertions.assertThat;

class CodeGeneratorsTest {
    private final SecureRandomCodeGenerator random = new SecureRandomCodeGenerator();

    @Test
    void randomCodesUseTheAlphabetAndTheFormat() {
        for (int i = 0; i < 200; i++) {
            String code = random.codeFor("A", "marta");
            assertThat(code).matches("[" + CodeFormat.ALPHABET + "]{4}-[" + CodeFormat.ALPHABET + "]{4}");
        }
    }

    @Test
    void demoGeneratorGivesFixedCodesAndDelegatesTheRest() {
        DemoCodeGenerator demo = new DemoCodeGenerator(random);
        assertThat(demo.codeFor("DEMO-0001", "marta")).isEqualTo("MARTA-2026");
        assertThat(demo.codeFor("DEMO-0001", "duarte")).isEqualTo("DUARTE-2026");
        assertThat(demo.codeFor("DEMO-0001", "outro")).matches("[A-Z0-9]{4}-[A-Z0-9]{4}");
    }
}
