package pt.marazul.network.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.network.application.ConsumptionRatesPort;
import pt.marazul.network.application.SegmentRepository;
import pt.marazul.network.domain.ConsumptionRates;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JdbcSegmentRepositoryIT {
    @Autowired
    SegmentRepository repository;

    @Autowired
    ConsumptionRatesPort rates;

    @Autowired
    JdbcTemplate jdbc;

    private final String hotel = "hotel-" + UUID.randomUUID();
    private final String beach = "praia-" + UUID.randomUUID();

    @Test
    void aSavedSegmentIsReadBackInItsDirectionOnly() {
        Segment segment = new Segment(hotel, beach, 7000, 60, 10);
        repository.save(segment);

        assertThat(repository.findDirect(hotel, beach)).contains(segment);
        assertThat(repository.findDirect(beach, hotel)).isEmpty();
        assertThat(repository.existsBetween(beach, hotel)).isTrue();
        assertThat(repository.findAll()).contains(segment);
    }

    @Test
    void theDatabaseKeepsOneSegmentPerPairOfLocations() {
        repository.save(new Segment(hotel, beach, 7000, 60, 10));

        assertThatThrownBy(() -> repository.save(new Segment(beach, hotel, 7000, 10, 60)))
                .isInstanceOf(BusinessRuleConflict.class);
        assertThat(repository.existsBetween(hotel, beach)).isTrue();
    }

    @Test
    void theDatabaseRefusesASegmentWithoutDistance() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO network_segment (from_code, to_code, distance_meters, climb_meters, descent_meters)
                VALUES (?, ?, 0, 60, 10)""", hotel, beach))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theConsumptionRatesComeFromTheContractInForce() {
        assertThat(rates.current()).isEqualTo(new ConsumptionRates(150, 6));
    }
}
