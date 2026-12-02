package pt.marazul.identity.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountRepository;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.infrastructure.SecurityConfiguration;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(IdentityController.class)
@Import({SecurityConfiguration.class, StaffAccountService.class, JwtService.class})
class StaffAccountsWebMvcTest {
    private static final StaffAccount SOFIA = account("sofia@marazul.test", "Sofia", StaffRole.ADMINISTRATOR, true);
    private static final StaffAccount NIDIA = account("nidia@marazul.test", "Nídia", StaffRole.TECHNICIAN, true);

    @Autowired
    MockMvc mvc;

    @MockitoBean
    StaffAccountRepository repository;

    @MockitoBean
    GuestLoginService guestLogin;

    private static StaffAccount account(String email, String name, StaffRole role, boolean active) {
        return new StaffAccount(UUID.randomUUID(), email, name, "$argon2-hash", role, active);
    }

    @Test
    @WithMockUser(username = "sofia@marazul.test", roles = "ADMINISTRATOR")
    void theAdministratorListsAccountsWithoutPasswordHashes() throws Exception {
        when(repository.findAll()).thenReturn(List.of(NIDIA, SOFIA));

        mvc.perform(get("/api/auth/staff"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].email").value("nidia@marazul.test"))
                .andExpect(jsonPath("$[0].role").value("TECHNICIAN"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void onlyTheAdministratorListsAccounts() throws Exception {
        mvc.perform(get("/api/auth/staff"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void listingWithoutASessionIs401() throws Exception {
        mvc.perform(get("/api/auth/staff")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "sofia@marazul.test", roles = "ADMINISTRATOR")
    void theAdministratorDeactivatesAnotherAccount() throws Exception {
        when(repository.findById(NIDIA.id())).thenReturn(Optional.of(NIDIA));
        when(repository.update(any())).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(patch("/api/auth/staff/{id}/deactivate", NIDIA.id()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("nidia@marazul.test"))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    @WithMockUser(username = "sofia@marazul.test", roles = "ADMINISTRATOR")
    void theAdministratorCannotDeactivateTheirOwnAccount() throws Exception {
        when(repository.findById(SOFIA.id())).thenReturn(Optional.of(SOFIA));

        mvc.perform(patch("/api/auth/staff/{id}/deactivate", SOFIA.id()).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Não pode desativar a sua própria conta."));
        verify(repository, never()).update(any());
    }

    @Test
    @WithMockUser(username = "sofia@marazul.test", roles = "ADMINISTRATOR")
    void deactivatingAnUnknownAccountIs404() throws Exception {
        mvc.perform(patch("/api/auth/staff/{id}/deactivate", UUID.randomUUID()).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void onlyTheAdministratorDeactivatesAccounts() throws Exception {
        mvc.perform(patch("/api/auth/staff/{id}/deactivate", NIDIA.id()).with(csrf()))
                .andExpect(status().isForbidden());
        verify(repository, never()).update(any());
    }

    @Test
    @WithMockUser(username = "nidia@marazul.test", roles = "TECHNICIAN")
    void theSessionReturnsTheSignedInAccount() throws Exception {
        when(repository.findByEmail("nidia@marazul.test")).thenReturn(Optional.of(NIDIA));

        mvc.perform(get("/api/auth/session"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Nídia"))
                .andExpect(jsonPath("$.role").value("TECHNICIAN"));
    }

    @Test
    @WithMockUser(username = "nidia@marazul.test", roles = "TECHNICIAN")
    void theSessionOfADeactivatedAccountIs401() throws Exception {
        when(repository.findByEmail("nidia@marazul.test"))
                .thenReturn(Optional.of(account("nidia@marazul.test", "Nídia", StaffRole.TECHNICIAN, false)));

        mvc.perform(get("/api/auth/session")).andExpect(status().isUnauthorized());
    }

    @Test
    void theSessionWithoutACookieIs401() throws Exception {
        mvc.perform(get("/api/auth/session")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutClearsTheSessionCookie() throws Exception {
        mvc.perform(post("/api/auth/logout").with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString(IdentityController.AUTH_COOKIE + "="),
                        containsString("Max-Age=0"),
                        containsString("HttpOnly"))));
    }

    @Test
    void logoutWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/api/auth/logout")).andExpect(status().isForbidden());
    }
}
