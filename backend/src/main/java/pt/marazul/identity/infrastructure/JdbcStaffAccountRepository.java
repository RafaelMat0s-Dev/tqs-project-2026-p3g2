package pt.marazul.identity.infrastructure;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import pt.marazul.identity.application.StaffAccountRepository;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcStaffAccountRepository implements StaffAccountRepository {
    private static final String COLUMNS = "id, email, display_name, password_hash, role, active";
    private static final RowMapper<StaffAccount> ROW = (rs, row) -> new StaffAccount(
            rs.getObject("id", UUID.class),
            rs.getString("email"),
            rs.getString("display_name"),
            rs.getString("password_hash"),
            StaffRole.valueOf(rs.getString("role")),
            rs.getBoolean("active"));

    private final JdbcTemplate jdbc;

    JdbcStaffAccountRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<StaffAccount> findByEmail(String email) {
        return jdbc.query("SELECT " + COLUMNS + " FROM staff_account WHERE email = ?", ROW, email).stream().findFirst();
    }

    @Override
    public Optional<StaffAccount> findById(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM staff_account WHERE id = ?", ROW, id).stream().findFirst();
    }

    @Override
    public List<StaffAccount> findAll() {
        return jdbc.query("SELECT " + COLUMNS + " FROM staff_account ORDER BY email", ROW);
    }

    @Override
    public StaffAccount save(StaffAccount account) {
        try {
            jdbc.update("INSERT INTO staff_account (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?)",
                    account.id(), account.email(), account.displayName(), account.passwordHash(),
                    account.role().name(), account.active());
        } catch (DuplicateKeyException exception) {
            throw new StaffAccountService.DuplicateStaffEmailException(account.email());
        }
        return account;
    }

    @Override
    public StaffAccount update(StaffAccount account) {
        jdbc.update("UPDATE staff_account SET display_name = ?, password_hash = ?, role = ?, active = ? WHERE id = ?",
                account.displayName(), account.passwordHash(), account.role().name(), account.active(), account.id());
        return account;
    }
}
