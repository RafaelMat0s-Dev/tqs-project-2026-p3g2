package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class SegmentSteps {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    private final ApiSteps api;
    private final StaffAccountService accounts;
    private final Map<String, String> locationCodes = new HashMap<>();
    private String lastFrom;
    private String lastTo;

    public SegmentSteps(ApiSteps api, StaffAccountService accounts) {
        this.api = api;
        this.accounts = accounts;
    }

    @Dado("que o Rui está autenticado como operador")
    public void oRuiEstaAutenticadoComoOperador() {
        String email = "rui-" + UUID.randomUUID() + "@marazul.test";
        accounts.create(email, "Rui Sampaio", PASSWORD, StaffRole.COORDINATOR);
        api.autenticar(email, PASSWORD);
    }

    @Dado("que o Hotel Alvina Mar e a Praia da Ribeira estão registados como locais")
    public void osLocaisEstaoRegistados() {
        String scenario = UUID.randomUUID().toString().substring(0, 8);
        locationCodes.put("Hotel Alvina Mar", "hotel-alvina-mar-" + scenario);
        locationCodes.put("Praia da Ribeira", "praia-da-ribeira-" + scenario);
    }

    @Dado("o troço do {string} para a {string} com {int} km, {int} m de subida e {int} m de descida")
    public void oTroco(String from, String to, int km, int climb, int descent) {
        oRuiRegistaOTroco(from, to, km, climb, descent);
        api.aRespostaTemOEstado(201);
    }

    @Quando("o Rui regista o troço do {string} para a {string} com {int} km, {int} m de subida e {int} m de descida")
    public void oRuiRegistaOTroco(String from, String to, int km, int climb, int descent) {
        lastFrom = code(from);
        lastTo = code(to);
        api.envioOPedido("/api/segments", "{\"fromCode\":\"" + lastFrom + "\",\"toCode\":\"" + lastTo
                + "\",\"distanceMeters\":" + km * 1000 + ",\"climbMeters\":" + climb
                + ",\"descentMeters\":" + descent + "}");
    }

    @Quando("se pede o troço inverso")
    public void sePedeOTrocoInverso() {
        api.consulto("/api/segments/" + lastTo + "/" + lastFrom);
    }

    @Então("o consumo calculado do troço é de {} pp")
    public void oConsumoCalculadoE(String consumption) {
        BigDecimal expected = new BigDecimal(consumption.replace(',', '.'));
        assertThat(new BigDecimal(api.lastResponse().jsonPath().getString("consumptionPp")))
                .isEqualByComparingTo(expected);
    }

    @Então("o troço tem {int} km, {int} m de subida e {int} m de descida")
    public void oTrocoTem(int km, int climb, int descent) {
        var json = api.lastResponse().jsonPath();
        assertThat(json.getInt("distanceMeters")).isEqualTo(km * 1000);
        assertThat(json.getInt("climbMeters")).isEqualTo(climb);
        assertThat(json.getInt("descentMeters")).isEqualTo(descent);
    }

    @Então("continua a existir um só troço do {string} para a {string}")
    public void continuaAExistirUmSoTroco(String from, String to) {
        String fromCode = code(from);
        String toCode = code(to);
        api.consulto("/api/segments");
        api.aRespostaTemOEstado(200);
        List<Map<String, Object>> segments = api.lastResponse().jsonPath().getList("$");
        assertThat(segments).filteredOn(segment -> isBetween(segment, fromCode, toCode)).hasSize(1);
    }

    private static boolean isBetween(Map<String, Object> segment, String first, String second) {
        Object from = segment.get("fromCode");
        Object to = segment.get("toCode");
        return (first.equals(from) && second.equals(to)) || (second.equals(from) && first.equals(to));
    }

    private String code(String name) {
        assertThat(locationCodes).as("local registado no Contexto").containsKey(name);
        return locationCodes.get(name);
    }
}
