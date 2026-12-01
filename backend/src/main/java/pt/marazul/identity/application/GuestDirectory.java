package pt.marazul.identity.application;

import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GuestDirectory {
    /** Only active guests; a removed guest cannot log in. */
    Optional<Guest> findByCodeHash(String codeHash);

    /** Includes removed guests. */
    boolean existsByCodeHash(String codeHash);

    Optional<Stay> findStay(UUID stayId);

    Optional<Stay> findStayByExternalRef(String externalRef);

    Optional<Guest> findGuest(UUID guestId);

    /** Includes removed guests. */
    List<Guest> findGuestsByStay(UUID stayId);

    void save(Stay stay);

    void save(Guest guest);
}
