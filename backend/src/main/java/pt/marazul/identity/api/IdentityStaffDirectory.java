package pt.marazul.identity.api;

import org.springframework.stereotype.Component;
import pt.marazul.identity.application.StaffAccountRepository;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Component
public class IdentityStaffDirectory implements StaffDirectory {
    private static final Locale PT = Locale.forLanguageTag("pt-PT");

    private final StaffAccountRepository accounts;

    public IdentityStaffDirectory(StaffAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public List<StaffMember> activeTechnicians() {
        Collator collator = Collator.getInstance(PT);
        return accounts.findAll().stream()
                .filter(IdentityStaffDirectory::isActiveTechnician)
                .map(IdentityStaffDirectory::toMember)
                .sorted(Comparator.comparing(StaffMember::displayName, collator))
                .toList();
    }

    @Override
    public Optional<StaffMember> findActiveTechnician(UUID id) {
        return accounts.findById(id)
                .filter(IdentityStaffDirectory::isActiveTechnician)
                .map(IdentityStaffDirectory::toMember);
    }

    @Override
    public Optional<StaffMember> findActiveTechnicianByEmail(String email) {
        return accounts.findByEmail(StaffAccountService.normalizeEmail(email))
                .filter(IdentityStaffDirectory::isActiveTechnician)
                .map(IdentityStaffDirectory::toMember);
    }

    private static boolean isActiveTechnician(StaffAccount account) {
        return account.active() && account.role() == StaffRole.TECHNICIAN;
    }

    private static StaffMember toMember(StaffAccount account) {
        return new StaffMember(account.id(), account.displayName());
    }
}
