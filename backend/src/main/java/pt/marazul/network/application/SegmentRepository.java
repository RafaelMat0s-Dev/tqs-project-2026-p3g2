package pt.marazul.network.application;

import pt.marazul.network.domain.Segment;

import java.util.List;
import java.util.Optional;

public interface SegmentRepository {
    Optional<Segment> findDirect(String fromCode, String toCode);

    boolean existsBetween(String firstCode, String secondCode);

    void save(Segment segment);

    List<Segment> findAll();
}
