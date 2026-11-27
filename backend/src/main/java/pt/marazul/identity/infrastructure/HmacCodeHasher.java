package pt.marazul.identity.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import pt.marazul.identity.application.CodeHasher;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;

@Component
public class HmacCodeHasher implements CodeHasher {
    static final int MIN_PEPPER_BYTES = 32;
    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    public HmacCodeHasher(@Value("${marazul.identity.code-pepper}") String pepper) {
        byte[] bytes = pepper.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_PEPPER_BYTES) {
            throw new IllegalStateException("marazul.identity.code-pepper tem de ter pelo menos "
                    + MIN_PEPPER_BYTES + " bytes.");
        }
        this.key = new SecretKeySpec(bytes, ALGORITHM);
    }

    @Override
    public String hash(String code) {
        String normalized = code.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
