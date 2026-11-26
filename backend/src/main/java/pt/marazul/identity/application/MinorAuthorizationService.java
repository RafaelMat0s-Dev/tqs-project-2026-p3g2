package pt.marazul.identity.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.MinorAuthorizationRules;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Service
@Transactional
public class MinorAuthorizationService {
    private static final ZoneId ZONE = ZoneId.of("Europe/Lisbon");

    private final GuestDirectory directory;
    private final AgeRulesPort ageRules;
    private final Clock clock;

    public MinorAuthorizationService(GuestDirectory directory, AgeRulesPort ageRules, Clock clock) {
        this.directory = directory;
        this.ageRules = ageRules;
        this.clock = clock;
    }

    public Guest authorize(UUID adultId, UUID minorId) {
        Guest adult = activeGuest(adultId);
        Guest minor = activeGuest(minorId);
        rules().checkCanAuthorize(adult, minor, today());
        if (minor.authorization() != null) {
            return minor;
        }
        Guest authorized = minor.authorizedBy(adultId, clock.instant());
        directory.save(authorized);
        return authorized;
    }

    public void revoke(UUID adultId, UUID minorId) {
        Guest adult = activeGuest(adultId);
        Guest minor = activeGuest(minorId);
        rules().checkCanRevoke(adult, minor, today());
        if (minor.authorization() != null) {
            directory.save(minor.withoutAuthorization());
        }
    }

    private Guest activeGuest(UUID id) {
        return directory.findGuest(id).filter(Guest::isActive).orElseThrow(GuestNotFound::new);
    }

    private MinorAuthorizationRules rules() {
        return new MinorAuthorizationRules(ageRules.policy());
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
