package pt.marazul.identity.api;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestNotFound;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.MinorAuthorizationService;
import pt.marazul.identity.application.StayOccupants;
import pt.marazul.identity.application.StayOccupantsQuery;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/guests")
public class GuestController {
    private static final String BEARER = "Bearer ";

    private final GuestLoginService login;
    private final StayOccupantsQuery occupants;
    private final MinorAuthorizationService authorizations;

    public GuestController(GuestLoginService login, StayOccupantsQuery occupants,
                           MinorAuthorizationService authorizations) {
        this.login = login;
        this.occupants = occupants;
        this.authorizations = authorizations;
    }

    @GetMapping("/me/stay")
    public StayResponse myStay(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        GuestSession session = authenticate(authorization);
        try {
            return StayResponse.from(occupants.forGuest(session.guestId()));
        } catch (GuestNotFound e) {
            throw new Unauthenticated();
        }
    }

    @PostMapping("/{minorId}/authorization")
    public OccupantResponse authorize(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID minorId) {
        GuestSession session = authenticate(authorization);
        requireCaller(session);
        authorizations.authorize(session.guestId(), minorId);
        return occupants.forGuest(session.guestId()).occupants().stream()
                .filter(o -> o.id().equals(minorId)).findFirst().map(OccupantResponse::from)
                .orElseThrow(GuestNotFound::new);
    }

    @DeleteMapping("/{minorId}/authorization")
    public ResponseEntity<Void> revoke(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID minorId) {
        GuestSession session = authenticate(authorization);
        requireCaller(session);
        authorizations.revoke(session.guestId(), minorId);
        return ResponseEntity.noContent().build();
    }

    private void requireCaller(GuestSession session) {
        try {
            occupants.forGuest(session.guestId());
        } catch (GuestNotFound e) {
            throw new Unauthenticated();
        }
    }

    private GuestSession authenticate(String authorization) {
        if (authorization != null && authorization.startsWith(BEARER)) {
            return login.session(authorization.substring(BEARER.length()).strip()).orElseThrow(Unauthenticated::new);
        }
        throw new Unauthenticated();
    }

    @ExceptionHandler(Unauthenticated.class)
    ProblemDetail unauthenticated(HttpServletRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, "Sessão inválida ou expirada",
                "A sessão não é válida ou já expirou.", request);
    }

    @ExceptionHandler(GuestNotFound.class)
    ProblemDetail notFound(GuestNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Hóspede não encontrado", exception.getMessage(), request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    static class Unauthenticated extends RuntimeException { }

    public record OccupantResponse(UUID id, String name, boolean minor, boolean canBeAuthorized, boolean tooYoung,
                                   boolean authorized) {
        static OccupantResponse from(StayOccupants.Occupant o) {
            return new OccupantResponse(o.id(), o.name(), o.minor(), o.canBeAuthorized(), o.tooYoung(), o.authorized());
        }
    }

    public record MeResponse(UUID id, boolean adult) { }

    public record StayResponse(MeResponse me, List<OccupantResponse> occupants) {
        static StayResponse from(StayOccupants stay) {
            return new StayResponse(new MeResponse(stay.me().id(), stay.me().adult()),
                    stay.occupants().stream().map(OccupantResponse::from).toList());
        }
    }
}
