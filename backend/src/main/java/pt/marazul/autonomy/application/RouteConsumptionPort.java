package pt.marazul.autonomy.application;

import java.util.Optional;

public interface RouteConsumptionPort {
    Optional<Integer> consumptionTenthsPp(String from, String to);
}
