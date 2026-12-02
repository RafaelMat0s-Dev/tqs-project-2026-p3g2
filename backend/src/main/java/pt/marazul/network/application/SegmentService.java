package pt.marazul.network.application;

import org.springframework.stereotype.Service;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.math.BigDecimal;
import java.util.List;

@Service
public class SegmentService {
    public static final String SEGMENT_EXISTS = "SEGMENT_EXISTS";

    private final SegmentRepository segments;
    private final ConsumptionRatesPort rates;

    public SegmentService(SegmentRepository segments, ConsumptionRatesPort rates) {
        this.segments = segments;
        this.rates = rates;
    }

    public Segment register(Segment segment) {
        if (segments.existsBetween(segment.fromCode(), segment.toCode())) {
            throw new BusinessRuleConflict(SEGMENT_EXISTS, "Já existe um troço entre " + segment.fromCode()
                    + " e " + segment.toCode() + "; o sentido inverso é calculado a partir dele.");
        }
        segments.save(segment);
        return segment;
    }

    public Segment find(String fromCode, String toCode) {
        return segments.findDirect(fromCode, toCode)
                .or(() -> segments.findDirect(toCode, fromCode).map(Segment::inverse))
                .orElseThrow(() -> new SegmentNotFound(fromCode, toCode));
    }

    public List<Segment> list() {
        return segments.findAll();
    }

    public BigDecimal consumptionPp(Segment segment) {
        return segment.consumptionPp(rates.current());
    }
}
