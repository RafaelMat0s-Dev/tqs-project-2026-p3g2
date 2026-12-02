package pt.marazul.cucumber.steps;

import io.cucumber.java.Before;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class IdentitySteps {

    private static final String PASSWORD = "uma-palavra-passe-segura";
    private static final String NIDIA_PASSWORD = "palavra-passe-da-nidia";
    private static final String NIDIA_EMAIL = "nidia@marazul.test";
    private static final Map<String, StaffRole> ROLES = Map.of(
            "coordenador", StaffRole.COORDINATOR,
            "técnico", StaffRole.TECHNICIAN,
            "gestora do cliente", StaffRole.CLIENT_MANAGER);

    private final StaffAccountService accounts;
    private final ApiSteps api;
    private final JdbcTemplate jdbc;

    public IdentitySteps(StaffAccountService accounts, ApiSteps api, JdbcTemplate jdbc) {
        this.accounts = accounts;
        this.api = api;
        this.jdbc = jdbc;
    }

    @Before
    public void removeNidia() {
        jdbc.update("DELETE FROM staff_account WHERE email = ?", NIDIA_EMAIL);
    }

    @Dado("que a Sofia está autenticada como administradora")
    public void sofiaAutenticadaComoAdministradora() {
        String adminEmail = "sofia-" + UUID.randomUUID() + "@marazul.test";
        accounts.create(adminEmail, "Sofia Administradora", PASSWORD, StaffRole.ADMINISTRATOR);
        api.autenticar(adminEmail, PASSWORD);
    }

    @Dado("que a Sofia criou a conta da Nídia com o papel técnico")
    public void sofiaCriouAContaDaNidia() {
        accounts.create(NIDIA_EMAIL, "Nídia Tavares", NIDIA_PASSWORD, StaffRole.TECHNICIAN);
    }

    @Dado("que existe a conta ativa da Nídia com o email {string}")
    public void existeAContaAtivaDaNidia(String email) {
        accounts.create(email, "Nídia Tavares", NIDIA_PASSWORD, StaffRole.TECHNICIAN);
    }

    @Dado("que existe a conta desativada da Nídia com o email {string}")
    public void existeAContaDesativadaDaNidia(String email) {
        var nidia = accounts.create(email, "Nídia Tavares", NIDIA_PASSWORD, StaffRole.TECHNICIAN);
        accounts.deactivate(nidia.id(), "sofia@marazul.test");
    }

    @Dado("que já existe uma conta com o email {string}")
    public void jaExisteUmaContaComOEmail(String email) {
        accounts.create(email, "Conta Existente", NIDIA_PASSWORD, StaffRole.TECHNICIAN);
    }

    @Dado("uma conta com o papel {} autenticada")
    public void umaContaComOPapelAutenticada(String role) {
        String email = "conta-" + UUID.randomUUID() + "@marazul.test";
        accounts.create(email, "Conta de Teste", PASSWORD, ROLES.get(role));
        api.autenticar(email, PASSWORD);
    }

    @Dado("que ninguém está autenticado")
    public void ninguemEstaAutenticado() {
        api.terminarSessao();
    }

    @Quando("a Nídia entra com o email {string} e a palavra-passe certa")
    public void nidiaEntra(String email) {
        api.envioOPedido("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"" + NIDIA_PASSWORD + "\"}");
    }

    @Então("não fica nenhuma conta com o email {string}")
    public void naoFicaNenhumaConta(String email) {
        assertThat(accountsWithEmail(email)).isZero();
    }

    @Então("continua a existir uma só conta com o email {string}")
    public void continuaAExistirUmaSoConta(String email) {
        assertThat(accountsWithEmail(email)).isEqualTo(1);
    }

    @Então("o cookie de sessão é HttpOnly, Secure e SameSite {string}")
    public void oCookieDeSessao(String sameSite) {
        String cookie = api.lastResponse().getHeaders().getValues("Set-Cookie").stream()
                .filter(header -> header.startsWith(IdentityController.AUTH_COOKIE + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("A resposta não define o cookie de sessão"));
        assertThat(cookie).contains("HttpOnly", "Secure", "SameSite=" + sameSite);
    }

    private long accountsWithEmail(String email) {
        return accounts.list().stream()
                .filter(account -> account.email().equals(StaffAccountService.normalizeEmail(email)))
                .count();
    }
}
