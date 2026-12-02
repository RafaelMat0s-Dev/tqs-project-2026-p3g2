package pt.marazul.fleet.infrastructure;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("marazul.demo")
record DemoFleetProperties(boolean enabled, int fleetSize, List<String> hubs) { }
