package pt.marazul.booking.api;

import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import pt.marazul.booking.application.ReservationService;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class ReservationController {
    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping
    public ReservationResponse reserve(@RequestBody ReservationRequest request, Authentication authentication) {
        throw new UnsupportedOperationException("SCRUM-28 Task 6");
    }

    @GetMapping("/{id}")
    public ReservationResponse get(@PathVariable UUID id, Authentication authentication) {
        throw new UnsupportedOperationException("SCRUM-28 Task 6");
    }

    public record ReservationRequest(@NotNull UUID vehicleId, String paymentMethod) { }

    public record ReservationResponse(UUID id, UUID vehicleId, String vehicleCode, String status, Instant startsAt,
                                      Instant expiresAt, Instant endsAt, long depositCents) { }
}
