package pt.marazul.trip.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.support.ContractFixtures;
import pt.marazul.support.FixedContractFacade;
import pt.marazul.trip.application.ReturnDeadlinePort;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContractReturnDeadlineAdapterTest {

    @Test
    void theTermsComeFromTheContractVersionOfTheReservation() {
        ContractReturnDeadlineAdapter adapter = new ContractReturnDeadlineAdapter(new FixedContractFacade(
                ContractFixtures.terms().returnDeadline(LocalTime.of(19, 0)).roundTripSpeedKmh(12).build()));

        assertThat(adapter.termsFor(1)).isEqualTo(new ReturnDeadlinePort.Terms(LocalTime.of(19, 0), 12));
    }

    @Test
    void theDefaultContractHasTheDeadlineAt18h00AndTheSpeedAt15() {
        ContractReturnDeadlineAdapter adapter = new ContractReturnDeadlineAdapter(new FixedContractFacade());

        assertThat(adapter.termsFor(1)).isEqualTo(new ReturnDeadlinePort.Terms(LocalTime.of(18, 0), 15));
    }

    @Test
    void anUnknownContractVersionIsAnError() {
        ContractReturnDeadlineAdapter adapter = new ContractReturnDeadlineAdapter(new FixedContractFacade());

        assertThatThrownBy(() -> adapter.termsFor(9)).isInstanceOf(IllegalStateException.class)
                .hasMessage("A versão 9 do contrato não existe.");
    }
}
