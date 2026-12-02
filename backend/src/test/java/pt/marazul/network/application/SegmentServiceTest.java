package pt.marazul.network.application;

import org.junit.jupiter.api.Test;
import pt.marazul.network.domain.ConsumptionRates;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.domain.BusinessRuleConflict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SegmentServiceTest {
    private static final String HOTEL = "hotel-alvina-mar";
    private static final String BEACH = "praia-da-ribeira";
    private static final Segment HOTEL_TO_BEACH = new Segment(HOTEL, BEACH, 7000, 60, 10);

    private final InMemorySegments segments = new InMemorySegments();
    private final SegmentService service = new SegmentService(segments, () -> new ConsumptionRates(150, 6));

    @Test
    void aRegisteredSegmentIsFoundInItsDirection() {
        service.register(HOTEL_TO_BEACH);

        assertThat(service.find(HOTEL, BEACH)).isEqualTo(HOTEL_TO_BEACH);
        assertThat(service.consumptionPp(service.find(HOTEL, BEACH))).isEqualByComparingTo("14.1");
    }

    @Test
    void theInverseIsDerivedAndNotStored() {
        service.register(HOTEL_TO_BEACH);

        Segment inverse = service.find(BEACH, HOTEL);

        assertThat(inverse).isEqualTo(new Segment(BEACH, HOTEL, 7000, 10, 60));
        assertThat(service.consumptionPp(inverse)).isEqualByComparingTo("11.1");
        assertThat(service.list()).containsExactly(HOTEL_TO_BEACH);
    }

    @Test
    void theSameSegmentIsNotRegisteredTwice() {
        service.register(HOTEL_TO_BEACH);

        assertThatThrownBy(() -> service.register(HOTEL_TO_BEACH))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        error -> assertThat(error.rule()).isEqualTo(SegmentService.SEGMENT_EXISTS));
        assertThat(service.list()).hasSize(1);
    }

    @Test
    void theInverseOfAnExistingSegmentIsNotRegisteredEither() {
        service.register(HOTEL_TO_BEACH);

        assertThatThrownBy(() -> service.register(HOTEL_TO_BEACH.inverse()))
                .isInstanceOf(BusinessRuleConflict.class);
        assertThat(service.list()).hasSize(1);
    }

    @Test
    void anUnknownSegmentIsNotFound() {
        assertThatThrownBy(() -> service.find(HOTEL, BEACH))
                .isInstanceOf(SegmentNotFound.class)
                .hasMessageContaining(HOTEL).hasMessageContaining(BEACH);
    }

    @Test
    void theConsumptionUsesTheRatesInForce() {
        SegmentService withOtherRates = new SegmentService(segments, () -> new ConsumptionRates(300, 12));

        assertThat(withOtherRates.consumptionPp(HOTEL_TO_BEACH)).isEqualByComparingTo("28.2");
    }
}
