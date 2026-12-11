package pt.marazul.network.api;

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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.network.application.SegmentNotFound;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/segments")
@Tag(name = "Troços da rede", description = "Distância e desnível entre dois locais, de que sai o consumo de bateria de cada percurso (US-E3-02, BR2).")
@SecurityRequirement(name = "staffSession")
@SecurityRequirement(name = "guestBearer")
public class SegmentController {
    private final SegmentService service;

    public SegmentController(SegmentService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Registar um troço entre dois locais",
            description = "Registe um só sentido: o inverso é calculado a partir dele, com a subida e a descida trocadas, e registar o mesmo par outra vez dá 409. O consumo, em pontos percentuais de bateria, calcula-se com os coeficientes de consumo do contrato em vigor. Distância e desníveis não podem ser negativos (BR2).")
    @ApiResponse(responseCode = "201", description = "Troço registado, com o consumo calculado")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e administradora, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "409", description = "Já existe um troço entre os dois locais (SEGMENT_EXISTS)")
    @ApiResponse(responseCode = "422", description = "Valores negativos (BR2)")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('COORDINATOR', 'ADMINISTRATOR')")
    public SegmentView register(@Valid @RequestBody RegisterSegmentRequest request) {
        return view(service.register(request.toSegment()));
    }

    @GetMapping("/{fromCode}/{toCode}")
    @Operation(summary = "Obter um troço",
            description = "Devolve a distância, os desníveis e o consumo estimado do troço no sentido pedido; se só existe o sentido contrário, devolve-o invertido.",
            parameters = {@Parameter(name = "fromCode", in = ParameterIn.PATH, description = "Código do local de partida", example = "hotel-alvina-mar"), @Parameter(name = "toCode", in = ParameterIn.PATH, description = "Código do local de chegada", example = "miradouro-da-costa-norte")})
    @ApiResponse(responseCode = "200", description = "Troço")
    @ApiResponse(responseCode = "401", description = "Sem sessão: entre como hóspede (POST /api/auth/guest) ou como equipa (POST /api/auth/login)")
    @ApiResponse(responseCode = "404", description = "Não há troço registado neste sentido")
    public SegmentView find(@PathVariable String fromCode, @PathVariable String toCode) {
        return view(service.find(fromCode, toCode));
    }

    @Operation(summary = "Listar todos os troços",
            description = "Devolve todos os troços registados, com o consumo calculado com o contrato em vigor.")
    @ApiResponse(responseCode = "200", description = "Troços da rede")
    @ApiResponse(responseCode = "401", description = "Sem sessão: entre como hóspede (POST /api/auth/guest) ou como equipa (POST /api/auth/login)")
    @GetMapping
    public List<SegmentView> list() {
        return service.list().stream().map(this::view).toList();
    }

    @ExceptionHandler(SegmentNotFound.class)
    ProblemDetail notFound(SegmentNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Troço não encontrado");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    private SegmentView view(Segment segment) {
        return new SegmentView(segment.fromCode(), segment.toCode(), segment.distanceMeters(),
                segment.climbMeters(), segment.descentMeters(), service.consumptionPp(segment));
    }

    @Schema(description = "Pedido para registar um troço")
    public record RegisterSegmentRequest(
            @Schema(description = "Código do local de partida (máximo 64 caracteres)") @NotNull @Size(max = 64) String fromCode,
            @Schema(description = "Código do local de chegada (máximo 64 caracteres)") @NotNull @Size(max = 64) String toCode,
            @Schema(description = "Distância em metros; não negativa (BR2)") @NotNull Integer distanceMeters,
            @Schema(description = "Subida acumulada em metros; não negativa (BR2)") @NotNull Integer climbMeters,
            @Schema(description = "Descida acumulada em metros; não negativa (BR2)") @NotNull Integer descentMeters) {

        Segment toSegment() {
            return new Segment(fromCode, toCode, distanceMeters, climbMeters, descentMeters);
        }
    }
}
