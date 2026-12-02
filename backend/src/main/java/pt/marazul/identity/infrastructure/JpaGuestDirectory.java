package pt.marazul.identity.infrastructure;

import org.springframework.stereotype.Repository;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.MinorAuthorization;
import pt.marazul.identity.domain.Stay;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaGuestDirectory implements GuestDirectory {
    private final StayRepository stays;
    private final GuestRepository guests;

    public JpaGuestDirectory(StayRepository stays, GuestRepository guests) {
        this.stays = stays;
        this.guests = guests;
    }

    @Override
    public Optional<Guest> findByCodeHash(String codeHash) {
        return guests.findByCodeHashAndRemovedAtIsNull(codeHash).map(JpaGuestDirectory::toDomain);
    }

    @Override
    public boolean existsByCodeHash(String codeHash) {
        return guests.existsByCodeHash(codeHash);
    }

    @Override
    public Optional<Stay> findStay(UUID stayId) {
        return stays.findById(stayId).map(JpaGuestDirectory::toDomain);
    }

    @Override
    public Optional<Stay> findStayByExternalRef(String externalRef) {
        return stays.findByExternalRef(externalRef).map(JpaGuestDirectory::toDomain);
    }

    @Override
    public Optional<Guest> findGuest(UUID guestId) {
        return guests.findById(guestId).map(JpaGuestDirectory::toDomain);
    }

    @Override
    public List<Guest> findGuestsByStay(UUID stayId) {
        return guests.findByStayId(stayId).stream().map(JpaGuestDirectory::toDomain).toList();
    }

    @Override
    public void save(Stay stay) {
        stays.saveAndFlush(new StayEntity(stay.id(), stay.externalRef(), stay.checkIn(), stay.checkOut()));
    }

    @Override
    public void save(Guest guest) {
        MinorAuthorization auth = guest.authorization();
        guests.saveAndFlush(new GuestEntity(guest.id(), guest.stayId(), guest.ref(), guest.name(),
                guest.birthDate(), guest.codeHash(), guest.removedAt(),
                auth == null ? null : auth.authorizedBy(), auth == null ? null : auth.authorizedAt()));
    }

    private static Stay toDomain(StayEntity e) {
        return new Stay(e.getId(), e.getExternalRef(), e.getCheckIn(), e.getCheckOut());
    }

    private static Guest toDomain(GuestEntity e) {
        MinorAuthorization auth = e.getAuthorizedBy() == null ? null
                : new MinorAuthorization(e.getAuthorizedBy(), e.getAuthorizedAt());
        return new Guest(e.getId(), e.getStayId(), e.getRef(), e.getName(), e.getBirthDate(), e.getCodeHash(),
                e.getRemovedAt(), auth);
    }
}
