package pt.marazul.gbfs.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.gbfs.domain.SystemProfile;
import pt.marazul.shared.infrastructure.ClockConfiguration;

@Configuration
class GbfsConfiguration {

    @Bean
    SystemProfile gbfsSystemProfile(@Value("${marazul.gbfs.system-id}") String systemId,
                                    @Value("${marazul.gbfs.name}") String name,
                                    @Value("${marazul.gbfs.language}") String language,
                                    @Value("${marazul.gbfs.opening-hours}") String openingHours,
                                    @Value("${marazul.gbfs.feed-contact-email}") String feedContactEmail) {
        return new SystemProfile(systemId, name, language, openingHours, feedContactEmail,
                ClockConfiguration.OPERATING_ZONE.getId());
    }
}
