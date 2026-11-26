package pt.marazul.identity.domain;

import java.time.Instant;
import java.util.UUID;

public record MinorAuthorization(UUID authorizedBy, Instant authorizedAt) { }
