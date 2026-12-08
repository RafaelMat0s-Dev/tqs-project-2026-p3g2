package pt.marazul.booking.application;

import org.springframework.stereotype.Service;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.VehicleSearch;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class VehicleSearchService {
    private final HubVehicleCatalog catalog;
    private final MinimumBatteryPort minimumBattery;
    private final DestinationEligibilityPort destinations;
    private final ReservationRepository reservations;
    private final BookingTermsPort terms;
    private final Clock clock;

    public VehicleSearchService(HubVehicleCatalog catalog, MinimumBatteryPort minimumBattery,
                                DestinationEligibilityPort destinations, ReservationRepository reservations,
                                BookingTermsPort terms, Clock clock) {
        this.catalog = catalog;
        this.minimumBattery = minimumBattery;
        this.destinations = destinations;
        this.reservations = reservations;
        this.terms = terms;
        this.clock = clock;
    }

    public List<HubVehicle> search(String hubId, Optional<String> type, Optional<String> destination) {
        int minimum = minimumBattery.minimumBatteryPercentage();
        Optional<String> wanted = destination.map(String::strip).filter(d -> !d.isEmpty());
        if (wanted.isEmpty()) {
            return VehicleSearch.reservable(freeAt(hubId), type, minimum);
        }
        // BR1 and BR3 compose: the vehicle needs the higher of the two minimums; no known route means no result.
        return destinations.requiredBatteryPercentage(hubId, wanted.get())
                .map(required -> VehicleSearch.reservable(freeAt(hubId), type, Math.max(required, minimum)))
                .orElse(List.of());
    }

    private List<HubVehicle> freeAt(String hubId) {
        Set<UUID> occupied = occupiedFromNow();
        return catalog.availableAt(hubId).stream().filter(vehicle -> !occupied.contains(vehicle.id())).toList();
    }

    private Set<UUID> occupiedFromNow() {
        Instant now = clock.instant();
        return reservations.findOccupyingBetween(now, now.plus(terms.current().maxDuration())).stream()
                .map(Reservation::vehicleId)
                .collect(Collectors.toSet());
    }
}
