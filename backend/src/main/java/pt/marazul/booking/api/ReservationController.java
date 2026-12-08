package pt.marazul.booking.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import pt.marazul.booking.domain.NotReservationOwner;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationStartNotInFuture;
import pt.marazul.booking.domain.Vehicle;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class ReservationController {
    private static final String DEFAULT_PAYMENT_METHOD = "tok_visa";
    private static final int MAX_PAYMENT_METHOD_LENGTH = 64;
    private static final String ACCESS_DENIED_TYPE = "urn:marazul:erro:acesso-negado";
    private static final String INVALID_REQUEST_TYPE = "urn:marazul:erro:pedido-invalido";

    private final ReservationService service;
    private final BookingTermsPort termsPort;

    public ReservationController(ReservationService service, BookingTermsPort termsPort) {
        this.service = service;
        this.termsPort = termsPort;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> reserve(@Valid @RequestBody ReservationRequest request, Authentication authentication) {
        String guestId = authentication.getName();
        String paymentMethod = request.paymentMethod() == null ? DEFAULT_PAYMENT_METHOD : request.paymentMethod();
        Reservation reservation = request.startsAt() == null
                ? service.reserveNow(request.vehicleId(), guestId, paymentMethod)
                : service.reserveScheduled(request.vehicleId(), guestId, request.startsAt(), paymentMethod);
        return ResponseEntity.status(HttpStatus.CREATED).body(response(reservation));
    }

    @GetMapping("/mine")
    public List<BookingResponse> mine(Authentication authentication) {
        return service.mine(authentication.getName()).stream().map(this::response).toList();
    }

    @DeleteMapping("/{id}")
    public BookingResponse cancel(@PathVariable UUID id, Authentication authentication) {
        return response(service.cancel(id, authentication.getName()));
    }

    @GetMapping("/terms")
    public BookingTermsResponse terms() {
        BookingTermsPort.BookingTerms terms = termsPort.current();
        return new BookingTermsResponse(terms.depositCents(), (int) terms.pickupWindow().toMinutes(),
                (int) terms.maxDuration().toMinutes());
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable UUID id, Authentication authentication) {
        return service.find(id).filter(r -> r.guestId().equals(authentication.getName()))
                .map(this::response).orElseThrow(ReservationNotFound::new);
    }

    @ExceptionHandler(ReservationNotFound.class)
    ProblemDetail notFound(ReservationNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setType(URI.create("urn:marazul:erro:nao-encontrado"));
        problem.setTitle("Reserva não encontrada");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler(NotReservationOwner.class)
    ProblemDetail notOwner(NotReservationOwner exception, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, ACCESS_DENIED_TYPE, "Acesso negado", exception.getMessage(), request);
    }

    @ExceptionHandler(ReservationStartNotInFuture.class)
    ProblemDetail startNotInFuture(ReservationStartNotInFuture exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, INVALID_REQUEST_TYPE, "Pedido inválido", exception.getMessage(), request);
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(type));
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    private BookingResponse response(Reservation reservation) {
        Vehicle vehicle = service.findVehicle(reservation.vehicleId()).orElse(null);
        return BookingResponse.of(reservation, vehicle == null ? null : vehicle.code(), vehicle == null ? null : vehicle.hubId());
    }

    public record BookingTermsResponse(long depositCents, int pickupWindowMinutes, int maxDurationMinutes) { }

    public record ReservationRequest(@NotNull UUID vehicleId, Instant startsAt,
                                     @Size(max = MAX_PAYMENT_METHOD_LENGTH) String paymentMethod) { }
}
