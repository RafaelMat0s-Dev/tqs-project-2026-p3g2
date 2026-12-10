package pt.marazul.maintenance.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.support.ContractFixtures;
import pt.marazul.support.FixedContractFacade;

import static org.assertj.core.api.Assertions.assertThat;

class ContractSlaHoursAdapterTest {

    @Test
    void mapsEachSeverityToItsContractHours() {
        var facade = new FixedContractFacade(ContractFixtures.terms()
                .slaCriticalHours(3).slaNormalHours(25).slaPlannedHours(71).build());
        var adapter = new ContractSlaHoursAdapter(facade);

        assertThat(adapter.hoursFor(Severity.CRITICAL)).isEqualTo(3);
        assertThat(adapter.hoursFor(Severity.NORMAL)).isEqualTo(25);
        assertThat(adapter.hoursFor(Severity.PLANNED)).isEqualTo(71);
    }
}
