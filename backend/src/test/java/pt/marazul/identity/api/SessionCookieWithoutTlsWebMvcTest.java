package pt.marazul.identity.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountRepository;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.infrastructure.SecurityConfiguration;

import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = IdentityController.class, properties = "marazul.security.cookie-secure=false")
@Import({SecurityConfiguration.class, StaffAccountService.class, JwtService.class})
class SessionCookieWithoutTlsWebMvcTest {
    private static final String EMAIL = "sofia@marazul.test";
    private static final String PASSWORD = "palavra-passe-longa";

    @Autowired
    MockMvc mvc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @MockitoBean
    StaffAccountRepository repository;

    @MockitoBean
    GuestLoginService guestLogin;

    @Test
    void theSessionCookieHasNoSecureFlagWhenTlsIsOff() throws Exception {
        StaffAccount sofia = new StaffAccount(UUID.randomUUID(), EMAIL, "Sofia",
                passwordEncoder.encode(PASSWORD), StaffRole.ADMINISTRATOR, true);
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(sofia));

        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString(IdentityController.AUTH_COOKIE + "="),
                        containsString("HttpOnly"),
                        containsString("SameSite=Strict"),
                        not(containsString("Secure")))));
    }
}
