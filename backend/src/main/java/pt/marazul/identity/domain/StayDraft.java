package pt.marazul.identity.domain;

import java.time.Instant;
import java.util.List;

public record StayDraft(String externalRef, Instant checkIn, Instant checkOut, List<OccupantDraft> occupants) { }
