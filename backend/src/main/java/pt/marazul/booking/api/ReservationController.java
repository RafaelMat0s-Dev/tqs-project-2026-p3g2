package pt.marazul.booking.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Reservas", description = "Reserva imediata e por período, consulta e cancelamento (US-E6-02, US-E6-03). Só o hóspede, com o token da sessão; o hóspede vem sempre do token, nunca do pedido. A reserva fica presa à versão do contrato em vigor quando é feita.")
@SecurityRequirement(name = "guestBearer")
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

    @Operation(summary = "Reservar uma bicicleta",
            description = "Sem `startsAt`, a reserva é imediata e a janela de levantamento (BR6) conta a partir de agora. Com `startsAt`, reserva para essa hora, que tem de estar no futuro. A caução do contrato é pré-autorizada no cartão (BR9); se for recusada, a reserva não se faz. Uma bicicleta só tem uma reserva por período (BR7) e o hóspede só pode ter uma reserva ou viagem ativa (BR8). `paymentMethod` é opcional e, sem ele, usa-se o cartão de demonstração.")
    @ApiResponse(responseCode = "201", description = "Reserva criada")
    @ApiResponse(responseCode = "400", description = "Pedido inválido, ou `startsAt` não está no futuro")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "Falta o cabeçalho CSRF (GET /api/auth/csrf) ou o papel da conta não tem permissão")
    @ApiResponse(responseCode = "409", description = "O período colide com outra reserva da bicicleta (BR7)")
    @ApiResponse(responseCode = "422", description = "Regra violada (Problem Details com `rule`): BR1 bicicleta indisponível ou com pouca bateria, BR8 o hóspede já tem uma reserva ativa, BR9 caução recusada, BR13 ou BR14 o hóspede não pode reservar")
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
    @Operation(summary = "Listar as minhas reservas",
            description = "Devolve as reservas do hóspede autenticado, em todos os estados.")
    @ApiResponse(responseCode = "200", description = "Reservas do hóspede (pode ser lista vazia)")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "A sessão não é de hóspede")
    public List<BookingResponse> mine(Authentication authentication) {
        return service.mine(authentication.getName()).stream().map(this::response).toList();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancelar uma reserva",
            description = "Só se cancela uma reserva `RESERVED`, que ainda não foi levantada e não passou do prazo. A caução pré-autorizada é libertada depois de o cancelamento ficar gravado. Devolve a reserva já com `cancelledAt`.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da reserva", example = "7d3a9c52-1e84-4b60-b2f7-0c5e8a1d4f96")})
    @ApiResponse(responseCode = "200", description = "Reserva cancelada")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "A reserva é de outro hóspede, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Reserva não encontrada")
    @ApiResponse(responseCode = "409", description = "A reserva já não se pode cancelar (já levantada, expirada ou terminada)")
    public BookingResponse cancel(@PathVariable UUID id, Authentication authentication) {
        return response(service.cancel(id, authentication.getName()));
    }

    @GetMapping("/terms")
    @Operation(summary = "Condições da reserva em vigor",
            description = "Devolve a caução, a janela de levantamento e a duração máxima do contrato em vigor, para a interface mostrar antes de o hóspede confirmar.")
    @ApiResponse(responseCode = "200", description = "Condições em vigor")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "A sessão não é de hóspede")
    public BookingTermsResponse terms() {
        BookingTermsPort.BookingTerms terms = termsPort.current();
        return new BookingTermsResponse(terms.depositCents(), (int) terms.pickupWindow().toMinutes(),
                (int) terms.maxDuration().toMinutes());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obter uma reserva",
            description = "Só devolve reservas do próprio hóspede; a de outro hóspede responde 404 como se não existisse.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da reserva", example = "7d3a9c52-1e84-4b60-b2f7-0c5e8a1d4f96")})
    @ApiResponse(responseCode = "200", description = "Reserva")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "404", description = "Reserva não encontrada ou de outro hóspede")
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

    @Schema(description = "Condições da reserva em vigor")
    public record BookingTermsResponse(@Schema(description = "Caução pré-autorizada, em cêntimos (BR9)") long depositCents, @Schema(description = "Minutos, a contar do início da reserva, em que se pode desbloquear (BR6)") int pickupWindowMinutes, @Schema(description = "Duração máxima da reserva, em minutos (BR11)") int maxDurationMinutes) { }

    @Schema(description = "Pedido de reserva")
    public record ReservationRequest(@Schema(description = "Identificador da bicicleta (campo `id` da pesquisa)") @NotNull UUID vehicleId, @Schema(description = "Início da reserva (UTC); omitido significa agora, e se vier tem de estar no futuro") Instant startsAt,
                                     @Schema(description = "Token do meio de pagamento (máximo 64 caracteres); omitido usa o cartão de demonstração") @Size(max = MAX_PAYMENT_METHOD_LENGTH) String paymentMethod) { }
}
