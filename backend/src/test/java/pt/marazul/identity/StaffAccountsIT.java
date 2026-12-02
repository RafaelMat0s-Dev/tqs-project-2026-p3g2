package pt.marazul.identity;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountRepository;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StaffAccountsIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    @Autowired MockMvc mvc;
    @Autowired StaffAccountService accounts;
    @Autowired StaffAccountRepository repository;
    @Autowired JdbcTemplate jdbc;

    private static String unique(String name) {
        return name + "-" + UUID.randomUUID().toString().substring(0, 8) + "@marazul.test";
    }

    private Cookie login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    @Test
    void accountsAreStoredInPostgresqlWithAnArgon2HashOnly() {
        String email = unique("rui");
        StaffAccount rui = accounts.create(email, "Rui Sampaio", PASSWORD, StaffRole.COORDINATOR);

        String hash = jdbc.queryForObject("SELECT password_hash FROM staff_account WHERE id = ?", String.class, rui.id());
        assertThat(hash).startsWith("$argon2").doesNotContain(PASSWORD);
        assertThat(repository.findById(rui.id())).contains(rui);
        assertThat(repository.findByEmail(email)).contains(rui);
    }

    @Test
    void theDatabaseRejectsADuplicateEmailEvenWithoutTheServiceCheck() {
        String email = unique("nidia");
        accounts.create(email, "Nídia", PASSWORD, StaffRole.TECHNICIAN);
        StaffAccount copy = new StaffAccount(UUID.randomUUID(), email, "Outra", "$argon2-x", StaffRole.TECHNICIAN, true);

        assertThatThrownBy(() -> repository.save(copy)).isInstanceOf(StaffAccountService.DuplicateStaffEmailException.class);
    }

    @Test
    void theInitialAdministratorSurvivesARestartWithoutDuplicating() {
        String email = unique("sofia");

        assertThat(accounts.createAdministratorIfAbsent(email, PASSWORD)).isTrue();
        assertThat(accounts.createAdministratorIfAbsent(email, PASSWORD)).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM staff_account WHERE email = ?", Integer.class, email))
                .isEqualTo(1);
    }

    @Test
    void theAdministratorCreatesListsAndDeactivatesAnAccountAndTheSessionFollows() throws Exception {
        String sofiaEmail = unique("sofia");
        String nidiaEmail = unique("nidia");
        accounts.create(sofiaEmail, "Sofia", PASSWORD, StaffRole.ADMINISTRATOR);
        Cookie sofia = login(sofiaEmail, PASSWORD);

        mvc.perform(get("/api/auth/session").cookie(sofia))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(sofiaEmail))
                .andExpect(jsonPath("$.role").value("ADMINISTRATOR"));

        String created = mvc.perform(post("/api/auth/staff").with(csrf()).cookie(sofia)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + nidiaEmail + "\",\"displayName\":\"Nídia Tavares\","
                                + "\"password\":\"" + PASSWORD + "\",\"role\":\"TECHNICIAN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        String nidiaId = JsonPath.read(created, "$.id");

        mvc.perform(get("/api/auth/staff").cookie(sofia))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == '" + nidiaEmail + "')].role").value("TECHNICIAN"));

        Cookie nidia = login(nidiaEmail, PASSWORD);
        mvc.perform(get("/api/auth/session").cookie(nidia)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/staff").cookie(nidia)).andExpect(status().isForbidden());

        mvc.perform(patch("/api/auth/staff/{id}/deactivate", nidiaId).with(csrf()).cookie(sofia))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/auth/session").cookie(nidia)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/staff").cookie(nidia)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + nidiaEmail + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutReplacesTheCookieWithAnExpiredOne() throws Exception {
        String email = unique("helena");
        accounts.create(email, "Helena", PASSWORD, StaffRole.CLIENT_MANAGER);
        Cookie helena = login(email, PASSWORD);

        Cookie cleared = mvc.perform(post("/api/auth/logout").with(csrf()).cookie(helena))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie(IdentityController.AUTH_COOKIE);

        assertThat(cleared).isNotNull();
        assertThat(cleared.getMaxAge()).isZero();
        assertThat(cleared.getValue()).isEmpty();
    }
}
