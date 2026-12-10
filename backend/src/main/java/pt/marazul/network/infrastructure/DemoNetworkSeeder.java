package pt.marazul.network.infrastructure;

import java.util.List;
import java.util.function.Consumer;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.domain.BusinessRuleConflict;

public class DemoNetworkSeeder implements ApplicationRunner {
    static final List<Location> LOCATIONS = List.of(
            Location.hub("hotel-alvina-mar", "Hotel Alvina Mar", 37.0894, -8.2475, 20),
            Location.hub("praia-da-ribeira", "Praia da Ribeira", 37.0861, -8.2562, 20),
            Location.hub("sao-bras", "São Brás", 37.09195, -8.2562, 20),
            Location.pointOfInterest("miradouro-costa-norte", "Miradouro da Costa Norte", 37.1300, -8.2900));

    // São Brás fica sem troço de propósito: é o exemplo de «não há percurso conhecido».
    static final List<Segment> PLAN = List.of(
            new Segment("hotel-alvina-mar", "praia-da-ribeira", 7000, 60, 10),
            new Segment("hotel-alvina-mar", "miradouro-costa-norte", 6200, 410, 0));

    private final LocationService locationService;
    private final SegmentService segments;

    public DemoNetworkSeeder(LocationService locationService, SegmentService segments) {
        this.locationService = locationService;
        this.segments = segments;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    public int seed() {
        int changed = (int) LOCATIONS.stream().filter(locationService::registerOrUpdate).count();
        return changed + registerAll(PLAN, segments::register);
    }

    private static <T> int registerAll(List<T> items, Consumer<T> register) {
        int created = 0;
        for (T item : items) {
            try {
                register.accept(item);
                created++;
            } catch (BusinessRuleConflict exists) {
                continue;
            }
        }
        return created;
    }
}
