package pt.marazul.cucumber;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A reserva de cada hóspede no cenário. Os passos que criam reservas registam-na aqui e os passos que a
 * verificam (por exemplo, a caução) vão buscá-la pelo nome do hóspede, seja qual for a funcionalidade.
 */
public class GuestReservations {
    private final Map<String, UUID> byGuest = new HashMap<>();

    public void remember(String guest, UUID reservationId) {
        byGuest.put(guest, reservationId);
    }

    public UUID of(String guest) {
        UUID reservationId = byGuest.get(guest);
        if (reservationId == null) {
            throw new IllegalStateException("O cenário não criou nenhuma reserva para " + guest + ".");
        }
        return reservationId;
    }
}
