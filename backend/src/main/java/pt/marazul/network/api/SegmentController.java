package pt.marazul.network.api;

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
public class SegmentController {
    private final SegmentService service;

    public SegmentController(SegmentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('COORDINATOR', 'ADMINISTRATOR')")
    public SegmentView register(@Valid @RequestBody RegisterSegmentRequest request) {
        return view(service.register(request.toSegment()));
    }

    @GetMapping("/{fromCode}/{toCode}")
    public SegmentView find(@PathVariable String fromCode, @PathVariable String toCode) {
        return view(service.find(fromCode, toCode));
    }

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

    public record RegisterSegmentRequest(
            @NotNull @Size(max = 64) String fromCode,
            @NotNull @Size(max = 64) String toCode,
            @NotNull Integer distanceMeters,
            @NotNull Integer climbMeters,
            @NotNull Integer descentMeters) {

        Segment toSegment() {
            return new Segment(fromCode, toCode, distanceMeters, climbMeters, descentMeters);
        }
    }
}
