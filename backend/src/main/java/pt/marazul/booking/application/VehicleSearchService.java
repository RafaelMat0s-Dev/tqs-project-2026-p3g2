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
    private final ReservationRepository reservations;
    private final BookingTermsPort terms;
    private final Clock clock;

    public VehicleSearchService(HubVehicleCatalog catalog, MinimumBatteryPort minimumBattery,
                                ReservationRepository reservations, BookingTermsPort terms, Clock clock) {
        this.catalog = catalog;
        this.minimumBattery = minimumBattery;
        this.reservations = reservations;
        this.terms = terms;
        this.clock = clock;
    }

    public List<HubVehicle> search(String hubId, Optional<String> type) {
        Set<UUID> occupied = occupiedFromNow();
        List<HubVehicle> free = catalog.availableAt(hubId).stream().filter(vehicle -> !occupied.contains(vehicle.id())).toList();
        return VehicleSearch.reservable(free, type, minimumBattery.minimumBatteryPercentage());
    }

    private Set<UUID> occupiedFromNow() {
        Instant now = clock.instant();
        return reservations.findOccupyingBetween(now, now.plus(terms.current().maxDuration())).stream()
                .map(Reservation::vehicleId)
                .collect(Collectors.toSet());
    }
}
