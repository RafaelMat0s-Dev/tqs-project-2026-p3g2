package pt.marazul.fleet.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.fleet.domain.DemoVehicle;
import pt.marazul.shared.domain.BusinessRuleConflict;

class DemoFleetSeederTest {
    private static final List<DemoVehicle> PLAN = List.of(
            new DemoVehicle("B-01", "E_BIKE", "hub-5"),
            new DemoVehicle("B-02", "E_BIKE", "hub-6"),
            new DemoVehicle("B-03", "CARGO", "hotel-alvina-mar"));

    private FleetApi fleet;
    private DemoFleetSeeder seeder;

    private static VehicleView view(String code, String type, String hub, VehicleView.Status status) {
        return new VehicleView(UUID.nameUUIDFromBytes(code.getBytes()), code, type, hub, status, null, null);
    }

    @BeforeEach
    void setUp() {
        fleet = mock(FleetApi.class);
        when(fleet.findByCode(anyString())).thenReturn(Optional.empty());
        when(fleet.register(anyString(), anyString(), anyString())).thenAnswer(call -> view(call.getArgument(0),
                call.getArgument(1), call.getArgument(2), VehicleView.Status.DISABLED));
        when(fleet.activate(any(UUID.class))).thenAnswer(call -> view("B-00", "E_BIKE", "hub", VehicleView.Status.AVAILABLE));
        seeder = new DemoFleetSeeder(fleet, PLAN);
    }

    @Test
    void anEmptyFleetIsRegisteredAndActivatedThroughTheFleetApi() {
        assertThat(seeder.seed()).isEqualTo(3);

        verify(fleet).register("B-01", "E_BIKE", "hub-5");
        verify(fleet).register("B-02", "E_BIKE", "hub-6");
        verify(fleet).register("B-03", "CARGO", "hotel-alvina-mar");
        verify(fleet).activate(UUID.nameUUIDFromBytes("B-01".getBytes()));
        verify(fleet).activate(UUID.nameUUIDFromBytes("B-02".getBytes()));
        verify(fleet).activate(UUID.nameUUIDFromBytes("B-03".getBytes()));
    }

    @Test
    void vehiclesThatAlreadyExistAreLeftAsTheyAre() {
        when(fleet.findByCode("B-02"))
                .thenReturn(Optional.of(view("B-02", "E_BIKE", "hub-6", VehicleView.Status.MAINTENANCE)));

        assertThat(seeder.seed()).isEqualTo(2);

        verify(fleet, never()).register("B-02", "E_BIKE", "hub-6");
        verify(fleet, never()).activate(UUID.nameUUIDFromBytes("B-02".getBytes()));
    }

    @Test
    void aVehicleRegisteredMeanwhileByAnotherInstanceIsSkipped() {
        when(fleet.register("B-01", "E_BIKE", "hub-5"))
                .thenThrow(new BusinessRuleConflict("VEHICLE_CODE", "Já existe um veículo com o código B-01."));

        assertThat(seeder.seed()).isEqualTo(2);

        verify(fleet).register("B-03", "CARGO", "hotel-alvina-mar");
    }

    @Test
    void startingTheApplicationRunsTheSeeding() throws Exception {
        seeder.run(new DefaultApplicationArguments());

        verify(fleet).register("B-01", "E_BIKE", "hub-5");
    }

    @Test
    void theSeederIsOffByDefault() {
        new ApplicationContextRunner()
                .withBean(FleetApi.class, () -> fleet)
                .withUserConfiguration(DemoFleetConfiguration.class)
                .run(context -> assertThat(context).doesNotHaveBean(DemoFleetSeeder.class));
    }

    @Test
    void theSeederIsOnWithTheDemoPropertyAndUsesTheConfiguredFleet() {
        new ApplicationContextRunner()
                .withBean(FleetApi.class, () -> fleet)
                .withUserConfiguration(DemoFleetConfiguration.class)
                .withPropertyValues("marazul.demo.enabled=true", "marazul.demo.fleet-size=12",
                        "marazul.demo.hubs=hotel-alvina-mar,praia-da-ribeira,sao-bras")
                .run(context -> assertThat(context.getBean(DemoFleetSeeder.class).plan()).hasSize(12)
                        .extracting(DemoVehicle::hubCode).startsWith("praia-da-ribeira", "sao-bras", "hotel-alvina-mar"));
    }
}
