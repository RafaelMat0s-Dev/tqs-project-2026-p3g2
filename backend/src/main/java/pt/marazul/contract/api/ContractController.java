package pt.marazul.contract.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pt.marazul.contract.application.ContractService;
import pt.marazul.contract.domain.ContractHistory;
import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.contract.domain.ContractVersion;

import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/contract")
public class ContractController {
    private static final String STAFF_READERS = "hasAnyRole('ADMINISTRATOR', 'COORDINATOR', 'CLIENT_MANAGER')";

    private final ContractService service;

    public ContractController(ContractService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(STAFF_READERS)
    public ContractView current() {
        return ContractView.from(service.current());
    }

    @GetMapping("/versions")
    @PreAuthorize(STAFF_READERS)
    public List<ContractVersionHistoryView> versions() {
        ContractHistory history = new ContractHistory(service.allVersions());
        return history.versions().stream()
                .sorted(Comparator.comparingInt(ContractVersion::number).reversed())
                .map(version -> ContractVersionHistoryView.from(version,
                        history.changesFor(version.number()).stream().map(ContractChangeView::from).toList()))
                .toList();
    }

    @GetMapping("/versions/{number}")
    @PreAuthorize(STAFF_READERS)
    public ContractView version(@PathVariable int number) {
        return service.version(number).map(ContractView::from).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Não existe a versão " + number + " do contrato."));
    }

    @PutMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public ContractView publish(@Valid @RequestBody PublishContractRequest request, Authentication authentication) {
        String author = authentication == null ? null : authentication.getName();
        return ContractView.from(service.publish(request.toTerms(), request.effectiveFrom(), author));
    }

    @PatchMapping("/usage-rules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRATOR', 'CLIENT_MANAGER')")
    public ContractView updateUsageRules(@Valid @RequestBody UpdateUsageRulesRequest request,
                                         Authentication authentication) {
        String author = authentication == null ? null : authentication.getName();
        return ContractView.from(service.updateUsageRules(
                request.maxDurationMinutes(), request.minimumAge(), request.adultAge(),
                request.returnDeadline(), request.roundTripSpeedKmh(), author));
    }

    public record UpdateUsageRulesRequest(
            @NotNull Integer maxDurationMinutes,
            @NotNull Integer minimumAge,
            @NotNull Integer adultAge,
            LocalTime returnDeadline,
            Integer roundTripSpeedKmh) {
    }

    public record PublishContractRequest(
            Instant effectiveFrom,
            @NotNull Integer unlockFeeCents,
            @NotNull Integer perMinuteCents,
            @NotNull Integer depositCents,
            @NotNull Integer surchargePerMinuteCents,
            @NotNull Integer surchargeToleranceMinutes,
            @NotNull Integer surchargeCapCents,
            @NotNull Integer slaCriticalHours,
            @NotNull Integer slaNormalHours,
            @NotNull Integer slaPlannedHours,
            @NotNull Integer minimumBatteryPercentage,
            @NotNull Integer pickupWindowMinutes,
            @NotNull Integer maxDurationMinutes,
            @NotNull Integer minimumAge,
            @NotNull Integer adultAge,
            @NotNull Integer consumptionHundredthsPerKm,
            @NotNull Integer consumptionHundredthsPerClimbMeter,
            @NotNull Integer autonomyMarginTenthsPp,
            @NotNull LocalTime returnDeadline,
            @NotNull Integer roundTripSpeedKmh) {

        ContractTerms toTerms() {
            return new ContractTerms(unlockFeeCents, perMinuteCents, depositCents, surchargePerMinuteCents,
                    surchargeToleranceMinutes, surchargeCapCents, slaCriticalHours, slaNormalHours, slaPlannedHours,
                    minimumBatteryPercentage, pickupWindowMinutes, maxDurationMinutes, minimumAge, adultAge,
                    consumptionHundredthsPerKm, consumptionHundredthsPerClimbMeter, autonomyMarginTenthsPp,
                    returnDeadline, roundTripSpeedKmh);
        }
    }
}
