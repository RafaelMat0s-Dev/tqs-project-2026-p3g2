package pt.marazul.fleet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pt.marazul.fleet.domain.VehicleStatus.AVAILABLE;
import static pt.marazul.fleet.domain.VehicleStatus.DISABLED;
import static pt.marazul.fleet.domain.VehicleStatus.IN_USE;
import static pt.marazul.fleet.domain.VehicleStatus.MAINTENANCE;
import static pt.marazul.fleet.domain.VehicleStatus.RESERVED;
import static pt.marazul.fleet.domain.VehicleStatus.RETIRED;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

class VehicleOperationTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000017");

    private static final Map<VehicleOperation, VehicleStatus> TARGETS = Map.of(
            VehicleOperation.ACTIVATE, AVAILABLE,
            VehicleOperation.DEACTIVATE, DISABLED,
            VehicleOperation.RETIRE, RETIRED,
            VehicleOperation.RESERVE, RESERVED,
            VehicleOperation.RELEASE, AVAILABLE,
            VehicleOperation.START_TRIP, IN_USE,
            VehicleOperation.END_TRIP, AVAILABLE,
            VehicleOperation.SEND_TO_MAINTENANCE, MAINTENANCE,
            VehicleOperation.COMPLETE_MAINTENANCE, AVAILABLE);

    private static final Map<VehicleOperation, Set<VehicleStatus>> SOURCES = Map.of(
            VehicleOperation.ACTIVATE, Set.of(DISABLED, MAINTENANCE),
            VehicleOperation.DEACTIVATE, Set.of(AVAILABLE),
            VehicleOperation.RETIRE, Set.of(DISABLED, MAINTENANCE),
            VehicleOperation.RESERVE, Set.of(AVAILABLE),
            VehicleOperation.RELEASE, Set.of(RESERVED),
            VehicleOperation.START_TRIP, Set.of(RESERVED),
            VehicleOperation.END_TRIP, Set.of(IN_USE),
            VehicleOperation.SEND_TO_MAINTENANCE, Set.of(AVAILABLE, RESERVED, DISABLED, IN_USE),
            VehicleOperation.COMPLETE_MAINTENANCE, Set.of(MAINTENANCE));

    private static Vehicle vehicleIn(VehicleStatus status) {
        return new Vehicle(ID, "B-17", "bike", "Hotel Alvina Mar", status, null, null);
    }

    private static Stream<Arguments> operationsByInitialState() {
        return Stream.of(VehicleOperation.values()).flatMap(op -> Stream.of(VehicleStatus.values())
                .map(from -> Arguments.of(op, from)));
    }

    @Test
    void thereAreNineOperationsAndFiftyFourCombinations() {
        assertThat(VehicleOperation.values()).hasSize(9);
        assertThat(operationsByInitialState().count()).isEqualTo(54);
    }

    @ParameterizedTest(name = "{0} a partir de {1}")
    @MethodSource("operationsByInitialState")
    void operationAppliesOnlyFromItsOwnSources(VehicleOperation op, VehicleStatus from) {
        Vehicle vehicle = vehicleIn(from);

        assertThat(op.target()).isEqualTo(TARGETS.get(op));
        assertThat(op.accepts(from)).isEqualTo(SOURCES.get(op).contains(from));
        if (SOURCES.get(op).contains(from)) {
            assertThat(vehicle.apply(op).status()).isEqualTo(TARGETS.get(op));
        } else {
            assertThatThrownBy(() -> vehicle.apply(op))
                    .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> {
                        assertThat(e.rule()).isEqualTo("VEHICLE_LIFECYCLE");
                        assertThat(e.getMessage())
                                .isEqualTo("Transição inválida: " + from.label() + " → " + TARGETS.get(op).label());
                    });
        }
    }

    @Test
    void applyKeepsTheOtherFieldsOfTheVehicle() {
        Vehicle moved = vehicleIn(DISABLED).apply(VehicleOperation.ACTIVATE);

        assertThat(moved).isEqualTo(new Vehicle(ID, "B-17", "bike", "Hotel Alvina Mar", AVAILABLE, null, null));
    }

    @ParameterizedTest(name = "ACTIVATE a partir de {0} dá 422")
    @MethodSource("reservedAndInUse")
    void activateFromReservedOrInUseIsRejected(VehicleStatus from) {
        assertThatThrownBy(() -> vehicleIn(from).apply(VehicleOperation.ACTIVATE))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> {
                    assertThat(e.rule()).isEqualTo("VEHICLE_LIFECYCLE");
                    assertThat(e.getMessage()).isEqualTo("Transição inválida: " + from.label() + " → Disponível");
                });
    }

    private static Stream<VehicleStatus> reservedAndInUse() {
        return Stream.of(RESERVED, IN_USE);
    }

    @Test
    void releaseFromMaintenanceIsRejected() {
        assertThatThrownBy(() -> vehicleIn(MAINTENANCE).apply(VehicleOperation.RELEASE))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        e -> assertThat(e.getMessage()).isEqualTo("Transição inválida: Manutenção → Disponível"));
    }

    @Test
    void endTripFromReservedIsRejected() {
        assertThatThrownBy(() -> vehicleIn(RESERVED).apply(VehicleOperation.END_TRIP))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        e -> assertThat(e.getMessage()).isEqualTo("Transição inválida: Reservada → Disponível"));
    }

    @Test
    void completeMaintenanceFromDisabledIsRejected() {
        assertThatThrownBy(() -> vehicleIn(DISABLED).apply(VehicleOperation.COMPLETE_MAINTENANCE))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        e -> assertThat(e.getMessage()).isEqualTo("Transição inválida: Inativa → Disponível"));
    }
}
