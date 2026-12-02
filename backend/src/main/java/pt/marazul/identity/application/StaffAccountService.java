package pt.marazul.identity.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class StaffAccountService {
    private final StaffAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    public StaffAccountService(StaffAccountRepository accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    public StaffAccount create(String email, String displayName, String password, StaffRole role) {
        String normalizedEmail = normalizeEmail(email);
        if (accounts.findByEmail(normalizedEmail).isPresent()) {
            throw new DuplicateStaffEmailException(normalizedEmail);
        }
        if (password == null || password.length() < 12) {
            throw new InvalidStaffAccountException("A palavra-passe deve ter pelo menos 12 caracteres.");
        }
        StaffAccount account = new StaffAccount(
                UUID.randomUUID(), normalizedEmail, displayName.trim(), passwordEncoder.encode(password), role, true);
        return accounts.save(account);
    }

    public StaffAccount authenticate(String email, String password) {
        StaffAccount account = accounts.findByEmail(normalizeEmail(email))
                .orElseThrow(InvalidCredentialsException::new);
        if (!account.active() || !passwordEncoder.matches(password, account.passwordHash())) {
            throw new InvalidCredentialsException();
        }
        return account;
    }

    public List<StaffAccount> list() {
        return accounts.findAll();
    }

    public Optional<StaffAccount> findActive(String email) {
        return accounts.findByEmail(normalizeEmail(email)).filter(StaffAccount::active);
    }

    public Optional<StaffAccount> findActive(UUID id) {
        return accounts.findById(id).filter(StaffAccount::active);
    }

    public StaffAccount deactivate(UUID id, String actingEmail) {
        StaffAccount account = accounts.findById(id).orElseThrow(StaffAccountNotFoundException::new);
        if (account.email().equals(normalizeEmail(actingEmail))) {
            throw new InvalidStaffAccountException("Não pode desativar a sua própria conta.");
        }
        return accounts.update(account.deactivate());
    }

    public boolean createAdministratorIfAbsent(String email, String password) {
        if (accounts.findByEmail(normalizeEmail(email)).isPresent()) {
            return false;
        }
        create(email, "Administrador Mar Azul", password, StaffRole.ADMINISTRATOR);
        return true;
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static class DuplicateStaffEmailException extends RuntimeException {
        public DuplicateStaffEmailException(String email) {
            super("Já existe uma conta para o email " + email + ".");
        }
    }

    public static class InvalidStaffAccountException extends RuntimeException {
        public InvalidStaffAccountException(String message) {
            super(message);
        }
    }

    public static class InvalidCredentialsException extends RuntimeException {
        public InvalidCredentialsException() {
            super("Credenciais inválidas.");
        }
    }

    public static class StaffAccountNotFoundException extends RuntimeException {
        public StaffAccountNotFoundException() {
            super("Não existe essa conta de staff.");
        }
    }
}
