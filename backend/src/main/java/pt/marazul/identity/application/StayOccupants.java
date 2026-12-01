package pt.marazul.identity.application;

import java.util.List;
import java.util.UUID;

public record StayOccupants(Me me, List<Occupant> occupants) {
    public record Me(UUID id, boolean adult) { }

    public record Occupant(UUID id, String name, boolean minor, boolean canBeAuthorized, boolean tooYoung,
                           boolean authorized) { }
}
