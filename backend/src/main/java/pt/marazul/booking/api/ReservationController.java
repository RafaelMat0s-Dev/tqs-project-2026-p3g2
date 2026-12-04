package pt.marazul.booking.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import pt.marazul.booking.application.BookingTermsPort;
import pt.marazul.booking.application.ReservationNotFound;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.booking.domain.Reservation;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class ReservationController {
    private final ReservationService service;
    private final BookingTermsPort termsPort;

    public ReservationController(ReservationService service, BookingTermsPort termsPort) {
        this.service = service;
        this.termsPort = termsPort;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> reserve(@Valid @RequestBody ReservationRequest request, Authentication authentication) {
        Reservation reservation = service.reserveNow(request.vehicleId(), authentication.getName(),
                request.paymentMethod() == null ? "tok_visa" : request.paymentMethod());
        return ResponseEntity.status(HttpStatus.CREATED).body(response(reservation));
    }

    @GetMapping("/terms")
    public BookingTermsResponse terms() {
        BookingTermsPort.BookingTerms terms = termsPort.current();
        return new BookingTermsResponse(terms.depositCents(), (int) terms.pickupWindow().toMinutes(),
                (int) terms.maxDuration().toMinutes());
    }

    @GetMapping("/{id}")
    public ReservationResponse get(@PathVariable UUID id, Authentication authentication) {
        return service.find(id).filter(r -> r.guestId().equals(authentication.getName()))
                .map(this::response).orElseThrow(ReservationNotFound::new);
    }

    @ExceptionHandler(ReservationNotFound.class)
    ProblemDetail notFound(ReservationNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Reserva não encontrada");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    private ReservationResponse response(Reservation r) {
        return new ReservationResponse(r.id(), r.vehicleId(), service.vehicleCode(r.vehicleId()), r.status().name(),
                r.startsAt(), r.expiresAt(), r.endsAt(), r.depositCents());
    }

    public record BookingTermsResponse(long depositCents, int pickupWindowMinutes, int maxDurationMinutes) { }

    public record ReservationRequest(@NotNull UUID vehicleId, @Size(max = 64) String paymentMethod) { }

    public record ReservationResponse(UUID id, UUID vehicleId, String vehicleCode, String status, Instant startsAt,
                                      Instant expiresAt, Instant endsAt, long depositCents) { }
}
