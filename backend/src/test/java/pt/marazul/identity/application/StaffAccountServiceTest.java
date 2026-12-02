package pt.marazul.identity.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StaffAccountServiceTest {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    private InMemoryAccounts accounts;
    private StaffAccountService service;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryAccounts();
        service = new StaffAccountService(accounts, Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());
    }

    @Test
    void createsAccountWithArgon2HashAndNormalizedEmail() {
        StaffAccount account = service.create(" NIDIA@MARAZUL.TEST ", "Nídia Tavares", PASSWORD, StaffRole.TECHNICIAN);

        assertThat(account.email()).isEqualTo("nidia@marazul.test");
        assertThat(account.passwordHash()).startsWith("$argon2");
        assertThat(account.active()).isTrue();
        assertThat(service.authenticate("nidia@marazul.test", PASSWORD)).isEqualTo(account);
    }

    @Test
    void rejectsDuplicateEmailWithoutCreatingAnotherAccount() {
        service.create("nidia@marazul.test", "Nídia", PASSWORD, StaffRole.TECHNICIAN);

        assertThatThrownBy(() -> service.create("NIDIA@MARAZUL.TEST", "Outra Nídia",
                "outra-palavra-passe", StaffRole.COORDINATOR))
                .isInstanceOf(StaffAccountService.DuplicateStaffEmailException.class);
        assertThat(service.list()).extracting(StaffAccount::displayName).containsExactly("Nídia");
    }

    @ParameterizedTest(name = "palavra-passe com {0} caracteres")
    @ValueSource(ints = {0, 1, 11})
    void rejectsPasswordsShorterThan12Characters(int length) {
        String shortPassword = "x".repeat(length);

        assertThatThrownBy(() -> service.create("rui@marazul.test", "Rui", shortPassword, StaffRole.COORDINATOR))
                .isInstanceOf(StaffAccountService.InvalidStaffAccountException.class);
        assertThat(service.list()).isEmpty();
    }

    @Test
    void acceptsAPasswordOfExactly12Characters() {
        assertThat(service.create("rui@marazul.test", "Rui", "x".repeat(12), StaffRole.COORDINATOR).active()).isTrue();
    }

    @Test
    void rejectsDisabledAccountEvenWithCorrectPassword() {
        StaffAccount nidia = service.create("nidia@marazul.test", "Nídia", PASSWORD, StaffRole.TECHNICIAN);
        service.create("sofia@marazul.test", "Sofia", PASSWORD, StaffRole.ADMINISTRATOR);

        service.deactivate(nidia.id(), "sofia@marazul.test");

        assertThatThrownBy(() -> service.authenticate("nidia@marazul.test", PASSWORD))
                .isInstanceOf(StaffAccountService.InvalidCredentialsException.class);
    }

    @Test
    void rejectsAWrongPassword() {
        service.create("nidia@marazul.test", "Nídia", PASSWORD, StaffRole.TECHNICIAN);

        assertThatThrownBy(() -> service.authenticate("nidia@marazul.test", "palavra-passe-errada"))
                .isInstanceOf(StaffAccountService.InvalidCredentialsException.class);
    }

    @Test
    void listsEveryAccountOrderedByEmail() {
        service.create("rui@marazul.test", "Rui", PASSWORD, StaffRole.COORDINATOR);
        service.create("helena@marazul.test", "Helena", PASSWORD, StaffRole.CLIENT_MANAGER);
        service.create("nidia@marazul.test", "Nídia", PASSWORD, StaffRole.TECHNICIAN);

        assertThat(service.list()).extracting(StaffAccount::email)
                .containsExactly("helena@marazul.test", "nidia@marazul.test", "rui@marazul.test");
    }

    @Test
    void deactivatingKeepsTheAccountButMarksItInactive() {
        StaffAccount nidia = service.create("nidia@marazul.test", "Nídia", PASSWORD, StaffRole.TECHNICIAN);

        StaffAccount deactivated = service.deactivate(nidia.id(), "sofia@marazul.test");

        assertThat(deactivated.active()).isFalse();
        assertThat(service.list()).singleElement().extracting(StaffAccount::active).isEqualTo(false);
    }

    @Test
    void anAdministratorCannotDeactivateTheirOwnAccount() {
        StaffAccount sofia = service.create("sofia@marazul.test", "Sofia", PASSWORD, StaffRole.ADMINISTRATOR);

        assertThatThrownBy(() -> service.deactivate(sofia.id(), " SOFIA@marazul.test "))
                .isInstanceOf(StaffAccountService.InvalidStaffAccountException.class);
        assertThat(service.list()).singleElement().extracting(StaffAccount::active).isEqualTo(true);
    }

    @Test
    void deactivatingAnUnknownAccountIsNotFound() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.deactivate(unknown, "sofia@marazul.test"))
                .isInstanceOf(StaffAccountService.StaffAccountNotFoundException.class);
    }

    @Test
    void theSessionOnlyFindsActiveAccounts() {
        StaffAccount nidia = service.create("nidia@marazul.test", "Nídia", PASSWORD, StaffRole.TECHNICIAN);

        assertThat(service.findActive("NIDIA@marazul.test")).contains(nidia);

        service.deactivate(nidia.id(), "sofia@marazul.test");

        assertThat(service.findActive("nidia@marazul.test")).isEmpty();
        assertThat(service.findActive("ninguem@marazul.test")).isEmpty();
    }

    @Test
    void theInitialAdministratorIsCreatedOnlyOnce() {
        assertThat(service.createAdministratorIfAbsent("sofia@marazul.test", PASSWORD)).isTrue();
        assertThat(service.createAdministratorIfAbsent("SOFIA@marazul.test", PASSWORD)).isFalse();

        assertThat(service.list()).singleElement().extracting(StaffAccount::role).isEqualTo(StaffRole.ADMINISTRATOR);
    }

    private static final class InMemoryAccounts implements StaffAccountRepository {
        private final Map<UUID, StaffAccount> accounts = new LinkedHashMap<>();

        @Override
        public Optional<StaffAccount> findByEmail(String email) {
            return accounts.values().stream().filter(account -> account.email().equals(email)).findFirst();
        }

        @Override
        public Optional<StaffAccount> findById(UUID id) {
            return Optional.ofNullable(accounts.get(id));
        }

        @Override
        public List<StaffAccount> findAll() {
            return accounts.values().stream().sorted(Comparator.comparing(StaffAccount::email)).toList();
        }

        @Override
        public StaffAccount save(StaffAccount account) {
            if (findByEmail(account.email()).isPresent()) {
                throw new IllegalStateException("duplicate");
            }
            accounts.put(account.id(), account);
            return account;
        }

        @Override
        public StaffAccount update(StaffAccount account) {
            accounts.put(account.id(), account);
            return account;
        }
    }
}
