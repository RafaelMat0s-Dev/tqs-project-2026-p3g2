package pt.marazul.autonomy.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/hubs/{hubId}/percurso")
public class RouteController {
    private final AutonomyApi autonomy;

    public RouteController(AutonomyApi autonomy) {
        this.autonomy = autonomy;
    }

    @GetMapping
    public RouteView route(@PathVariable String hubId, @RequestParam(name = "destino", required = false) String destination) {
        return autonomy.route(hubId, destination)
                .map(route -> new RouteView(hubId, destination, true,
                        BigDecimal.valueOf(route.consumptionTenthsPp(), 1), route.requiredBatteryPercentage()))
                .orElseGet(() -> new RouteView(hubId, destination, false, null, null));
    }

    public record RouteView(String origin, String destination, boolean known, BigDecimal consumptionPp,
                            Integer requiredBatteryPercentage) {
    }
}
