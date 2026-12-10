package pt.marazul.cucumber.steps;

import io.cucumber.java.After;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.payment.application.TripSettlementService;
import pt.marazul.support.RecordingPaymentGateway;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class ChargeSteps {
    private final ApiSteps api;
    private final ReturnSteps returns;
    private final ContractFacade contract;
    private final ReservationRepository reservations;
    private final RecordingPaymentGateway payments;
    private final TripSettlementService settlements;
    private final MutableClock clock;

    public ChargeSteps(ApiSteps api, ReturnSteps returns, ContractFacade contract, ReservationRepository reservations,
                       RecordingPaymentGateway payments, TripSettlementService settlements, MutableClock clock) {
        this.api = api;
        this.returns = returns;
        this.contract = contract;
        this.reservations = reservations;
        this.payments = payments;
        this.settlements = settlements;
        this.clock = clock;
        payments.declineSeparateCharges(false);
    }

    @After
    public void acceptSeparateChargesAgain() {
        payments.declineSeparateCharges(false);
        payments.unavailable(false);
    }

    @Dado("que o serviço de pagamentos está em baixo")
    public void oServicoDePagamentosEstaEmBaixo() {
        payments.unavailable(true);
    }

    @Então("a liquidação da caução da/do {word} fica a ser tentada de novo")
    public void aLiquidacaoFicaASerTentadaDeNovo(String name) {
        assertThat(api.lastResponse().jsonPath().getString("settlement.status")).isEqualTo("FAILED");
        assertThat(api.lastResponse().jsonPath().getBoolean("settlement.retrying")).isTrue();
        assertThat(payments.captured()).extracting(Map.Entry::getKey).doesNotContain(authorizationOf(name));
    }

    @Quando("o serviço de pagamentos volta e a liquidação é tentada de novo")
    public void oServicoVoltaEALiquidacaoETentadaDeNovo() {
        payments.unavailable(false);
        clock.set(clock.instant().plus(settlements.policy().retryDelay()));
        settlements.retryDue();
        settlements.retryDue();
    }

    @Então("a viagem da/do {word} fica com {string} capturados da caução e {string} cobrados à parte, uma só vez")
    public void aViagemFicaLiquidada(String name, String captured, String charged) {
        ReturnSteps.Traveller traveller = returns.traveller(name);
        Response trip = given().accept(ContentType.JSON).header("Authorization", "Bearer " + traveller.guest().token())
                .get("/api/trips/{id}", traveller.tripId());
        assertThat(trip.jsonPath().getString("tripReturn.settlement.status")).isEqualTo("CHARGED");
        assertThat(trip.jsonPath().getLong("tripReturn.settlement.capturedCents")).isEqualTo(ReturnSteps.cents(captured));
        assertThat(trip.jsonPath().getLong("tripReturn.settlement.extraCents")).isEqualTo(ReturnSteps.cents(charged));
        assertThat(payments.captured()).filteredOn(entry -> entry.getKey().equals(authorizationOf(name)))
                .containsExactly(Map.entry(authorizationOf(name), ReturnSteps.cents(captured)));
        assertThat(payments.charged()).filteredOn(entry -> entry.getKey().equals(guestIdOf(name)))
                .containsExactly(Map.entry(guestIdOf(name), ReturnSteps.cents(charged)));
    }

    @Então("a caução da/do {word} foi capturada uma só vez por {string}")
    public void aCaucaoFoiCapturadaUmaSoVez(String name, String amount) {
        assertThat(payments.captured()).filteredOn(entry -> entry.getKey().equals(authorizationOf(name)))
                .containsExactly(Map.entry(authorizationOf(name), ReturnSteps.cents(amount)));
    }

    @Quando("um visitante sem sessão consulta o histórico de encargos")
    public void umVisitanteSemSessaoConsultaOHistorico() {
        api.respondWith(given().accept(ContentType.JSON).get("/api/charges"));
    }

    @Dado("que a versão {int} do contrato tem desbloqueio de {string}, {string} por minuto iniciado e caução de {string}")
    public void oTarifarioDoContrato(int version, String unlockFee, String perMinute, String deposit) {
        ContractView terms = contract.version(version).orElseThrow();
        assertThat(terms.unlockFeeCents()).isEqualTo(ReturnSteps.cents(unlockFee));
        assertThat(terms.perMinuteCents()).isEqualTo(ReturnSteps.cents(perMinute));
        assertThat(terms.depositCents()).isEqualTo(ReturnSteps.cents(deposit));
    }

    @Dado("que a versão {int} do contrato tem duração máxima de {int} min e sobretaxa de {string} por minuto após {int} min de tolerância, com limite de {string}")
    public void aSobretaxaDoContrato(int version, int maxDuration, String perMinute, int tolerance, String cap) {
        ContractView terms = contract.version(version).orElseThrow();
        assertThat(terms.maxDurationMinutes()).isEqualTo(maxDuration);
        assertThat(terms.surchargePerMinuteCents()).isEqualTo(ReturnSteps.cents(perMinute));
        assertThat(terms.surchargeToleranceMinutes()).isEqualTo(tolerance);
        assertThat(terms.surchargeCapCents()).isEqualTo(ReturnSteps.cents(cap));
    }

    @Dado("que o cartão da/do {word} recusa as cobranças à parte")
    public void oCartaoRecusaAsCobrancasAParte(String name) {
        payments.declineSeparateCharges(true);
    }

    @Então("a sobretaxa da viagem é de {string}")
    public void aSobretaxaDaViagemE(String amount) {
        assertThat(api.lastResponse().jsonPath().getLong("surchargeCents")).isEqualTo(ReturnSteps.cents(amount));
    }

    @Então("são capturados {string} da caução da/do {word}")
    public void saoCapturadosDaCaucao(String amount, String name) {
        long cents = ReturnSteps.cents(amount);
        assertThat(api.lastResponse().jsonPath().getLong("settlement.capturedCents")).isEqualTo(cents);
        assertThat(payments.captured()).contains(Map.entry(authorizationOf(name), cents));
    }

    @Então("são libertados {string} da caução da/do {word}")
    public void saoLibertadosDaCaucao(String amount, String name) {
        assertThat(api.lastResponse().jsonPath().getLong("settlement.releasedCents")).isEqualTo(ReturnSteps.cents(amount));
        assertThat(api.lastResponse().jsonPath().getLong("settlement.depositCents"))
                .isEqualTo(reservationOf(name).depositCents());
    }

    @Então("não é cobrado nada à parte à/ao {word}")
    public void naoECobradoNadaAParte(String name) {
        assertThat(api.lastResponse().jsonPath().getLong("settlement.extraCents")).isZero();
        assertThat(api.lastResponse().jsonPath().getString("settlement.status")).isEqualTo("CAPTURED");
        assertThat(payments.charged()).extracting(Map.Entry::getKey).doesNotContain(guestIdOf(name));
    }

    @Então("são cobrados {string} à parte à/ao {word}")
    public void saoCobradosAParte(String amount, String name) {
        long cents = ReturnSteps.cents(amount);
        assertThat(api.lastResponse().jsonPath().getLong("settlement.extraCents")).isEqualTo(cents);
        assertThat(api.lastResponse().jsonPath().getString("settlement.status")).isEqualTo("CHARGED");
        assertThat(payments.charged()).contains(Map.entry(guestIdOf(name), cents));
    }

    @Então("a/o {word} não tem nada pendente no histórico de encargos")
    public void naoTemNadaPendente(String name) {
        Response charges = chargesOf(name);
        assertThat(charges.jsonPath().getLong("pendingCents")).isZero();
        assertThat(charges.jsonPath().getString("charges[0].tripId")).isEqualTo(returns.traveller(name).tripId());
    }

    @Então("ficam pendentes {string} no histórico de encargos da/do {word}")
    public void ficamPendentesNoHistorico(String amount, String name) {
        long cents = ReturnSteps.cents(amount);
        Response charges = chargesOf(name);
        assertThat(charges.jsonPath().getLong("pendingCents")).isEqualTo(cents);
        assertThat(charges.jsonPath().getString("charges[0].tripId")).isEqualTo(returns.traveller(name).tripId());
        assertThat(charges.jsonPath().getString("charges[0].status")).isEqualTo("PENDING");
        assertThat(charges.jsonPath().getLong("charges[0].pendingCents")).isEqualTo(cents);
        assertThat(payments.charged()).extracting(Map.Entry::getKey).doesNotContain(guestIdOf(name));
    }

    private Response chargesOf(String name) {
        Response charges = given().accept(ContentType.JSON)
                .header("Authorization", "Bearer " + returns.traveller(name).guest().token()).get("/api/charges");
        assertThat(charges.statusCode()).as(charges.asPrettyString()).isEqualTo(200);
        return charges;
    }

    private Reservation reservationOf(String name) {
        return reservations.findById(returns.traveller(name).reservationId()).orElseThrow();
    }

    private String authorizationOf(String name) {
        return reservationOf(name).paymentAuthorizationId();
    }

    private String guestIdOf(String name) {
        return returns.traveller(name).guest().guestId().toString();
    }
}
