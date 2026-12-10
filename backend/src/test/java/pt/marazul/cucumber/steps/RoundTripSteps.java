package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.HubFixtures;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class RoundTripSteps {
    private static final BigDecimal METERS_PER_KM = BigDecimal.valueOf(1000);
    /** Antes de a Marta entrar: a sessão dura 8 h e os desbloqueios destes cenários são entre as 17h10 e as 17h20. */
    private static final Instant SCENARIO_START = LocalDate.of(2026, 12, 1).atTime(17, 0)
            .atZone(ClockConfiguration.OPERATING_ZONE).toInstant();

    private final ApiSteps api;
    private final LocationService locations;
    private final SegmentService segments;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private final MutableClock clock;
    private final ContractFacade contract;
    private final ReservationRepository reservations;
    private final VehicleRepository vehicles;
    private final GuestLoginSteps marta;
    private String hub;
    private String pointOfInterest;
    private VehicleView bike;
    private LocalTime expectedDeadline;

    public RoundTripSteps(ApiSteps api, LocationService locations, SegmentService segments, FleetApi fleet,
                          ApplicationEventPublisher events, MutableClock clock, ContractFacade contract,
                          ReservationRepository reservations, VehicleRepository vehicles, GuestLoginSteps marta) {
        this.api = api;
        this.locations = locations;
        this.segments = segments;
        this.fleet = fleet;
        this.events = events;
        this.clock = clock;
        this.contract = contract;
        this.reservations = reservations;
        this.vehicles = vehicles;
        this.marta = marta;
    }

    @Dado("o hub {string}")
    public void oHub(String name) {
        clock.set(SCENARIO_START);
        hub = HubFixtures.uniqueHub(name);
        locations.register(Location.hub(hub, name, 32.65, -16.91, 20));
    }

    @Dado("o ponto de interesse {string}, sem hub de devolução, a {} km, com {int} m de subida e {int} m de descida")
    public void oPontoDeInteresse(String name, String km, int climb, int descent) {
        pointOfInterest = HubFixtures.uniqueHub(name);
        locations.register(Location.pointOfInterest(pointOfInterest, name, 32.85, -17.02));
        int meters = new BigDecimal(km.replace(',', '.')).multiply(METERS_PER_KM).intValueExact();
        segments.register(new Segment(hub, pointOfInterest, meters, climb, descent));
    }

    @Dado("uma bicicleta disponível no hub com {int} % de bateria")
    public void umaBicicletaDisponivelNoHub(int battery) {
        bike = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", battery);
    }

    @Quando("a Marta procura veículos para o {string}")
    public void aMartaProcuraVeiculosPara(String name) {
        api.consulto("/api/hubs/" + hub + "/vehicles?destino=" + pointOfInterest);
    }

    @Então("a bicicleta consta na lista de veículos elegíveis")
    public void aBicicletaConsta() {
        assertThat(api.lastResponse().statusCode()).isEqualTo(200);
        assertThat(codes()).containsExactly(bike.code());
    }

    @Então("a bicicleta não consta na lista de veículos elegíveis")
    public void aBicicletaNaoConsta() {
        assertThat(api.lastResponse().statusCode()).isEqualTo(200);
        assertThat(codes()).doesNotContain(bike.code());
    }

    @Dado("a hora-limite de regresso é às {int}h{int}")
    public void aHoraLimiteDeRegressoE(int hour, int minute) {
        expectedDeadline = LocalTime.of(hour, minute);
    }

    @Dado("uma reserva da Marta para o {string}")
    public void umaReservaDaMartaPara(String name) {
        bike = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 80);
    }

    /** A reserva começa 5 minutos antes do desbloqueio, dentro da janela de levantamento, com o contrato em vigor. */
    @Quando("a Marta desbloqueia a bicicleta às {int}h{int}")
    public void aMartaDesbloqueiaABicicletaAs(int hour, int minute) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ClockConfiguration.OPERATING_ZONE);
        Instant unlockAt = today.atTime(hour, minute).atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
        Instant start = unlockAt.minus(Duration.ofMinutes(5));
        ContractView terms = contract.inForceAt(start);
        if (expectedDeadline != null) {
            assertThat(terms.returnDeadline()).isEqualTo(expectedDeadline);
        }
        Reservation reservation = reservations.insert(new Reservation(UUID.randomUUID(), bike.id(),
                marta.guestId().toString(), start, start.plus(Duration.ofMinutes(15)),
                start.plus(Duration.ofMinutes(240)), Reservation.Status.RESERVED, 2500, "sim_" + UUID.randomUUID(),
                terms.version()));
        vehicles.findById(bike.id()).ifPresent(vehicle -> vehicles.save(vehicle.withStatus(Vehicle.Status.RESERVED)));
        clock.set(unlockAt);
        api.envioOPedido("/api/trips", "{\"reservationId\":\"" + reservation.id() + "\",\"destinationCode\":\""
                + pointOfInterest + "\"}");
    }

    private List<String> codes() {
        return api.lastResponse().jsonPath().getList("code", String.class);
    }
}
