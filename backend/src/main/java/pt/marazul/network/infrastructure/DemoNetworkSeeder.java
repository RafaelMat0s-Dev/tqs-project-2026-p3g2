package pt.marazul.network.infrastructure;

import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.domain.BusinessRuleConflict;

public class DemoNetworkSeeder implements ApplicationRunner {
    // São Brás fica sem troço de propósito: é o exemplo de «não há percurso conhecido».
    static final List<Segment> PLAN = List.of(
            new Segment("hotel-alvina-mar", "praia-da-ribeira", 7000, 60, 10));

    private final SegmentService segments;

    public DemoNetworkSeeder(SegmentService segments) {
        this.segments = segments;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    public int seed() {
        int created = 0;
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
