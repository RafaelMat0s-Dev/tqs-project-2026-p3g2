package pt.marazul.network.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import pt.marazul.network.application.LocationService;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.network.application.LocationRepository;
import pt.marazul.network.domain.Location;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JdbcLocationRepositoryIT {
    @Autowired
    LocationRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    LocationService locationService;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String hotel = "hotel-alvina-mar-" + suffix;
    private final String viewpoint = "miradouro-da-costa-norte-" + suffix;

    private void insertRaw(String code, String kind, Integer docks) {
        jdbc.update("""
                INSERT INTO network_location (code, name, kind, latitude, longitude, docks)
                VALUES (?, 'Local de teste', ?, 32.65, -16.91, ?)""", code, kind, docks);
    }

    @Test
    void aHubIsSavedAndReadBack() {
        Location hub = Location.hub(hotel, "Hotel Alvina Mar", 32.65, -16.91, 12);
        repository.save(hub);

        assertThat(repository.findByCode(hotel)).contains(hub);
        assertThat(repository.exists(hotel)).isTrue();
        assertThat(repository.findAll()).contains(hub);
    }

    @Test
    void lockingAHubForAReturnOutsideATransactionIsRefused() {
        repository.save(Location.hub(hotel, "Hotel Alvina Mar", 32.65, -16.91, 12));

        assertThatThrownBy(() -> locationService.lockForReturn(hotel))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void aHubIsUpdatedWithNewCoordinatesAndDocks() {
        repository.save(Location.hub(hotel, "Hotel Alvina Mar", 32.65, -16.91, 12));
        Location moved = Location.hub(hotel, "Hotel Alvina Mar", 32.66, -16.92, 20);

        repository.update(moved);

        assertThat(repository.findByCode(hotel)).contains(moved);
    }

    @Test
    void aPointOfInterestIsSavedWithoutDocks() {
        Location poi = Location.pointOfInterest(viewpoint, "Miradouro da Costa Norte", 32.85, -17.02);
        repository.save(poi);

        assertThat(repository.findByCode(viewpoint)).contains(poi);
    }

    @Test
    void anUnknownCodeDoesNotExist() {
        assertThat(repository.exists("nao-existe-" + suffix)).isFalse();
        assertThat(repository.findByCode("nao-existe-" + suffix)).isEmpty();
    }

    @Test
    void theSameCodeTwiceIsAConflict() {
        repository.save(Location.hub(hotel, "Hotel Alvina Mar", 32.65, -16.91, 12));

        assertThatThrownBy(() -> repository.save(Location.pointOfInterest(hotel, "Outro", 32.85, -17.02)))
                .isInstanceOf(BusinessRuleConflict.class);
    }

    @ParameterizedTest(name = "a base de dados aceita um hub com {0} docas")
    @ValueSource(ints = {4, 40})
    void theDatabaseAcceptsHubsOnTheLimits(int docks) {
        assertThatCode(() -> insertRaw(hotel, "HUB", docks)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "a base de dados recusa um hub com {0} docas")
    @ValueSource(ints = {3, 41})
    void theDatabaseRefusesHubsOutsideTheLimits(int docks) {
        assertThatThrownBy(() -> insertRaw(hotel, "HUB", docks))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("network_location_hub_docks_4_to_40");
    }

    @Test
    void theDatabaseRefusesAHubWithoutDocks() {
        assertThatThrownBy(() -> insertRaw(hotel, "HUB", null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("network_location_hub_docks_4_to_40");
    }

    @Test
    void theDatabaseRefusesAPointOfInterestWithDocks() {
        assertThatThrownBy(() -> insertRaw(viewpoint, "POINT_OF_INTEREST", 12))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("network_location_poi_without_docks");
    }
}
