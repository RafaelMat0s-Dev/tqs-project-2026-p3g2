package pt.marazul.identity.infrastructure;

import org.springframework.stereotype.Repository;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryGuestDirectory implements GuestDirectory {
    private final Map<UUID, Guest> guests = new ConcurrentHashMap<>();
    private final Map<UUID, Stay> stays = new ConcurrentHashMap<>();

    @Override
    public Optional<Guest> findByCodeHash(String codeHash) {
        return guests.values().stream()
                .filter(g -> g.isActive() && codeHash.equals(g.codeHash()))
                .findFirst();
    }

    @Override
    public boolean existsByCodeHash(String codeHash) {
        return guests.values().stream().anyMatch(g -> codeHash.equals(g.codeHash()));
    }

    @Override
    public Optional<Stay> findStay(UUID stayId) {
        return Optional.ofNullable(stays.get(stayId));
    }

    @Override
    public Optional<Stay> findStayByExternalRef(String externalRef) {
        return stays.values().stream().filter(s -> s.externalRef().equals(externalRef)).findFirst();
    }

    @Override
    public Optional<Guest> findGuest(UUID guestId) {
        return Optional.ofNullable(guests.get(guestId));
    }

    @Override
    public List<Guest> findGuestsByStay(UUID stayId) {
        return guests.values().stream().filter(g -> g.stayId().equals(stayId)).toList();
    }

    @Override
    public void save(Stay stay) {
        stays.put(stay.id(), stay);
    }

    @Override
    public void save(Guest guest) {
        guests.put(guest.id(), guest);
    }
}
