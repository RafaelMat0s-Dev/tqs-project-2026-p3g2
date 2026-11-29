package pt.marazul.fleet.infrastructure;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.domain.DemoVehicle;
import pt.marazul.shared.domain.BusinessRuleConflict;

public class DemoFleetSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoFleetSeeder.class);

    private final FleetApi fleet;
    private final List<DemoVehicle> plan;

    public DemoFleetSeeder(FleetApi fleet, List<DemoVehicle> plan) {
        this.fleet = fleet;
        this.plan = List.copyOf(plan);
    }

    public List<DemoVehicle> plan() {
        return plan;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    public int seed() {
        int created = 0;
        for (DemoVehicle vehicle : plan) {
            if (fleet.findByCode(vehicle.code()).isPresent()) {
                continue;
            }
            try {
                fleet.activate(fleet.register(vehicle.code(), vehicle.type(), vehicle.hubCode()).id());
                created++;
            } catch (BusinessRuleConflict conflict) {
                log.info("Veículo de demonstração {} ignorado: {}", vehicle.code(), conflict.getMessage());
            }
        }
        log.info("Frota de demonstração: {} veículos registados e ativados, {} já existiam.", created,
                plan.size() - created);
        return created;
    }
}
