package pt.marazul.identity.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.identity.application.StaffAccountRepository;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityStaffDirectoryTest {

    private final FakeRepository repository = new FakeRepository();
    private final IdentityStaffDirectory directory = new IdentityStaffDirectory(repository);

    private StaffAccount nidia;
    private StaffAccount manager;
    private StaffAccount coordinator;
    private StaffAccount inactive;

    @BeforeEach
    void setUp() {
        nidia = account("nidia@marazul.test", "Nídia Tavares", StaffRole.TECHNICIAN, true);
        account("bruno@marazul.test", "Bruno Reis", StaffRole.TECHNICIAN, true);
        inactive = account("antigo@marazul.test", "Antigo Técnico", StaffRole.TECHNICIAN, false);
        manager = account("gestora@marazul.test", "Gestora Cliente", StaffRole.CLIENT_MANAGER, true);
        coordinator = account("coord@marazul.test", "Coordenador Frota", StaffRole.COORDINATOR, true);
    }

    @Test
    void activeTechniciansListsOnlyActiveTechniciansByName() {
        assertThat(directory.activeTechnicians()).extracting(StaffMember::displayName)
                .containsExactly("Bruno Reis", "Nídia Tavares");
    }

    @Test
    void findActiveTechnicianIgnoresOtherRolesAndInactive() {
        assertThat(directory.findActiveTechnician(manager.id())).isEmpty();
        assertThat(directory.findActiveTechnician(coordinator.id())).isEmpty();
        assertThat(directory.findActiveTechnician(inactive.id())).isEmpty();
        assertThat(directory.findActiveTechnician(UUID.randomUUID())).isEmpty();
        assertThat(directory.findActiveTechnician(nidia.id()))
                .contains(new StaffMember(nidia.id(), "Nídia Tavares"));
    }

    @Test
    void findActiveTechnicianByEmailNormalisesTheEmail() {
        assertThat(directory.findActiveTechnicianByEmail("  NIDIA@Marazul.test "))
                .contains(new StaffMember(nidia.id(), "Nídia Tavares"));
    }

    private StaffAccount account(String email, String name, StaffRole role, boolean active) {
        return repository.save(new StaffAccount(UUID.randomUUID(), email, name, "hash", role, active));
    }

    private static class FakeRepository implements StaffAccountRepository {
        private final List<StaffAccount> accounts = new ArrayList<>();

        @Override
        public Optional<StaffAccount> findByEmail(String email) {
            return accounts.stream().filter(a -> a.email().equals(email)).findFirst();
        }

        @Override
        public Optional<StaffAccount> findById(UUID id) {
            return accounts.stream().filter(a -> a.id().equals(id)).findFirst();
        }

        @Override
        public List<StaffAccount> findAll() {
            return List.copyOf(accounts);
        }

        @Override
        public StaffAccount save(StaffAccount account) {
            accounts.add(account);
            return account;
        }

        @Override
        public StaffAccount update(StaffAccount account) {
            return account;
        }
    }
}
