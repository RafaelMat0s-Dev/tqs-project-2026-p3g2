package pt.marazul.identity.infrastructure;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pt.marazul.identity.application.CodeGenerator;

import java.util.Map;

@Component
@Primary
@Profile("demo")
public class DemoCodeGenerator implements CodeGenerator {
    private static final Map<String, String> FIXED = Map.of(
            "marta", "MARTA-2026", "pedro", "PEDRO-2026", "duarte", "DUARTE-2026", "ines", "INES-2026");

    private final SecureRandomCodeGenerator random;

    public DemoCodeGenerator(SecureRandomCodeGenerator random) {
        this.random = random;
    }

    @Override
    public String codeFor(String externalRef, String occupantRef) {
        String fixed = FIXED.get(occupantRef);
        return fixed != null ? fixed : random.codeFor(externalRef, occupantRef);
    }
}
