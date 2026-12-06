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
    public RouteController(AutonomyApi autonomy) {
    }

    @GetMapping
    public RouteView route(@PathVariable String hubId, @RequestParam(name = "destino", required = false) String destination) {
        throw new UnsupportedOperationException("skeleton");
    }

    public record RouteView(String origin, String destination, boolean known, BigDecimal consumptionPp,
                            Integer requiredBatteryPercentage) {
    }
}
