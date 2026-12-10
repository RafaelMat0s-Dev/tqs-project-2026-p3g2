package pt.marazul.autonomy.api;

import pt.marazul.autonomy.application.Route;

import java.util.Optional;

public interface AutonomyApi {
    /** Vazio se não houver troço entre os hubs, se forem o mesmo ou se algum código vier vazio. */
    Optional<Route> route(String from, String to);

    /** Carga mínima (%) para ir de {@code from} a {@code to}; vazio nas mesmas condições de {@link #route}. */
    Optional<Integer> requiredBatteryPercentage(String from, String to);

    /**
     * BR4: consumo do regresso do destino ao hub de origem mais a margem, em décimas de pp (24,3 pp = 243); vazio se o
     * destino tiver hub, não existir ou não houver troço de regresso.
     */
    Optional<Integer> returnRequirementTenthsPp(String destinationCode, String originHubCode);

    boolean returnBreached(int requirementTenthsPp, int batteryPercentage);
}
