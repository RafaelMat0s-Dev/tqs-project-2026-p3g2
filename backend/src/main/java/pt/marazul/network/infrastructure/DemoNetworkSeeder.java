package pt.marazul.network.infrastructure;

import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.domain.BusinessRuleConflict;

public class DemoNetworkSeeder implements ApplicationRunner {
    static final List<Location> HUBS = List.of(
            Location.hub("hotel-alvina-mar", "Hotel Alvina Mar", 37.0894, -8.2475, 20),
            Location.hub("praia-da-ribeira", "Praia da Ribeira", 37.0861, -8.2562, 20),
            Location.hub("sao-bras", "São Brás", 37.1050, -8.2300, 20));

    // São Brás fica sem troço de propósito: é o exemplo de «não há percurso conhecido».
    static final List<Segment> PLAN = List.of(
            new Segment("hotel-alvina-mar", "praia-da-ribeira", 7000, 60, 10));

    private final LocationService locations;
    private final SegmentService segments;

    public DemoNetworkSeeder(LocationService locations, SegmentService segments) {
        this.locations = locations;
        this.segments = segments;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    public int seed() {
        int created = 0;
        for (Location hub : HUBS) {
            try {
                locations.register(hub);
                created++;
            } catch (BusinessRuleConflict exists) {
                continue;
            }
        }
        for (Segment segment : PLAN) {
            try {
                segments.register(segment);
                created++;
            } catch (BusinessRuleConflict exists) {
                continue;
            }
        }
        return created;
    }
}
