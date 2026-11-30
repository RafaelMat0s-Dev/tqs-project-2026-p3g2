
package pt.marazul.cucumber.steps;

import java.util.UUID;

import io.cucumber.java.pt.Dado;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;

public class IdentitySteps {

    private static final String PASSWORD = "uma-palavra-passe-segura";

    private final StaffAccountService accounts;
    private final ApiSteps api;

    private String adminEmail;

    public IdentitySteps(StaffAccountService accounts, ApiSteps api) {
        this.accounts = accounts;
        this.api = api;
    }

    @Dado("que a Sofia está autenticada como administradora")
    public void sofiaAutenticadaComoAdministradora() {
        adminEmail = "sofia-" + UUID.randomUUID() + "@marazul.test";

        accounts.create(
                adminEmail,
                "Sofia Administradora",
                PASSWORD,
                StaffRole.ADMINISTRATOR
        );

        api.login(adminEmail, PASSWORD);
    }

}


