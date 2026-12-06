package pt.marazul.network.api;

import org.springframework.stereotype.Component;
import pt.marazul.network.application.SegmentService;

import java.util.Optional;

@Component
public class ServiceNetworkApi implements NetworkApi {
    private final SegmentService segments;

    public ServiceNetworkApi(SegmentService segments) {
        this.segments = segments;
    }

    @Override
    public Optional<Integer> consumptionTenthsPp(String fromCode, String toCode) {
        throw new UnsupportedOperationException();
    }
}
