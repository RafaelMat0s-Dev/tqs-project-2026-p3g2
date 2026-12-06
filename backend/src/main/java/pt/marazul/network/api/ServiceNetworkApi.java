package pt.marazul.network.api;

import org.springframework.stereotype.Component;
import pt.marazul.network.application.SegmentNotFound;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;

import java.util.Optional;

@Component
public class ServiceNetworkApi implements NetworkApi {
    private final SegmentService segments;

    public ServiceNetworkApi(SegmentService segments) {
        this.segments = segments;
    }

    @Override
    public Optional<Integer> consumptionTenthsPp(String fromCode, String toCode) {
        try {
            Segment segment = segments.find(fromCode, toCode);
            return Optional.of(segments.consumptionPp(segment).movePointRight(1).intValueExact());
        } catch (SegmentNotFound notFound) {
            return Optional.empty();
        }
    }
}
