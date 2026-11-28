package pt.marazul.identity.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import pt.marazul.identity.application.CodeHasher;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

@Component
public class HmacCodeHasher implements CodeHasher {
    private static final SecureRandom RANDOM = new SecureRandom();
    static final int MIN_PEPPER_BYTES = 32;
    private static final String ALGORITHM = "HmacSHA256";

    private static final Logger LOG = LoggerFactory.getLogger(HmacCodeHasher.class);

    private final SecretKeySpec key;

    @Autowired
    public HmacCodeHasher(@Value("${marazul.identity.code-pepper:}") String pepper, Environment environment) {
        this(pepper, environment.acceptsProfiles(Profiles.of("prod")));
    }

    public HmacCodeHasher(String pepper) {
        this(pepper, false);
    }

    HmacCodeHasher(String pepper, boolean production) {
        byte[] bytes;
        if (pepper == null || pepper.isBlank()) {
            if (production) {
                throw new IllegalStateException("marazul.identity.code-pepper (CODE_PEPPER) é obrigatório em produção "
                        + "e tem de ter pelo menos " + MIN_PEPPER_BYTES + " bytes.");
            }
            bytes = new byte[MIN_PEPPER_BYTES];
            RANDOM.nextBytes(bytes);
            LOG.warn("CODE_PEPPER não está definido: foi gerado um pepper aleatório para este arranque. "
                    + "Os códigos das estadias importadas deixam de funcionar depois de um reinício; "
                    + "em produção defina CODE_PEPPER (openssl rand -base64 32).");
        } else {
            bytes = pepper.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < MIN_PEPPER_BYTES) {
                throw new IllegalStateException("marazul.identity.code-pepper tem de ter pelo menos "
                        + MIN_PEPPER_BYTES + " bytes.");
            }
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
