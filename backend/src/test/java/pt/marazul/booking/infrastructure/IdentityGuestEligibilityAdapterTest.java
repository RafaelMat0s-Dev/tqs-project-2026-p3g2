package pt.marazul.booking.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.identity.api.GuestFacade;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class IdentityGuestEligibilityAdapterTest {
    private static final Instant AT = Instant.parse("2026-06-15T12:00:00Z");
    private final GuestFacade facade = mock(GuestFacade.class);
    private final IdentityGuestEligibilityAdapter adapter = new IdentityGuestEligibilityAdapter(facade);

    @Test
    void delegatesToTheIdentityFacadeWithTheGuestUuidAndTheInstant() {
        UUID duarte = UUID.randomUUID();

        adapter.assertCanReserve(duarte.toString(), AT);

        verify(facade).assertCanReserve(duarte, AT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"marta", "", "123", "not-a-uuid"})
    void aGuestIdThatIsNotAUuidIsRefusedWithBr14WithoutCallingIdentity(String guestId) {
        assertThatThrownBy(() -> adapter.assertCanReserve(guestId, AT))
                .isInstanceOfSatisfying(ReservationRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR14"));
        verifyNoInteractions(facade);
    }
}
