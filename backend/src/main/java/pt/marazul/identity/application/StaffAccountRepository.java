package pt.marazul.identity.application;

import pt.marazul.identity.domain.StaffAccount;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffAccountRepository {
    Optional<StaffAccount> findByEmail(String email);

    Optional<StaffAccount> findById(UUID id);

    List<StaffAccount> findAll();

    StaffAccount save(StaffAccount account);

    StaffAccount update(StaffAccount account);
}
