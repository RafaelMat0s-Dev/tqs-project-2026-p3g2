package pt.marazul.identity.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.identity.application.CodeGenerator;
import pt.marazul.identity.domain.CodeFormat;

import java.security.SecureRandom;

@Component
public class SecureRandomCodeGenerator implements CodeGenerator {
    private final SecureRandom random = new SecureRandom();

    @Override
    public String codeFor(String externalRef, String occupantRef) {
        char[] chars = new char[CodeFormat.LENGTH];
        for (int i = 0; i < chars.length; i++) {
            chars[i] = CodeFormat.ALPHABET.charAt(random.nextInt(CodeFormat.ALPHABET.length()));
        }
        return CodeFormat.format(chars);
    }
}
