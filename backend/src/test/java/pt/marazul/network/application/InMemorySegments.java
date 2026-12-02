package pt.marazul.network.application;

import pt.marazul.network.domain.Segment;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InMemorySegments implements SegmentRepository {
    private final List<Segment> segments = new ArrayList<>();

    @Override
    public synchronized Optional<Segment> findDirect(String fromCode, String toCode) {
        return segments.stream()
                .filter(segment -> segment.fromCode().equals(fromCode) && segment.toCode().equals(toCode))
                .findFirst();
    }

    @Override
    public synchronized boolean existsBetween(String firstCode, String secondCode) {
        return findDirect(firstCode, secondCode).isPresent() || findDirect(secondCode, firstCode).isPresent();
    }

    @Override
    public synchronized void save(Segment segment) {
        segments.add(segment);
    }

    @Override
    public synchronized List<Segment> findAll() {
        return List.copyOf(segments);
    }
}
