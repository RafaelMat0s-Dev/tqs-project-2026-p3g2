package pt.marazul.network.infrastructure;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pt.marazul.network.application.SegmentRepository;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
class JdbcSegmentRepository implements SegmentRepository {
    private static final String SELECT =
            "SELECT from_code, to_code, distance_meters, climb_meters, descent_meters FROM network_segment ";

    private final JdbcTemplate jdbc;

    JdbcSegmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Segment> findDirect(String fromCode, String toCode) {
        return jdbc.query(SELECT + "WHERE from_code = ? AND to_code = ?", JdbcSegmentRepository::map, fromCode, toCode)
                .stream().findFirst();
    }

    @Override
    public boolean existsBetween(String firstCode, String secondCode) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM network_segment
                WHERE (from_code = ? AND to_code = ?) OR (from_code = ? AND to_code = ?)
                """, Integer.class, firstCode, secondCode, secondCode, firstCode);
        return count != null && count > 0;
    }

    @Override
    public void save(Segment segment) {
        try {
            jdbc.update("""
                    INSERT INTO network_segment (from_code, to_code, distance_meters, climb_meters, descent_meters)
                    VALUES (?, ?, ?, ?, ?)
                    """, segment.fromCode(), segment.toCode(), segment.distanceMeters(), segment.climbMeters(),
                    segment.descentMeters());
        } catch (DuplicateKeyException exception) {
            throw new BusinessRuleConflict(SegmentService.SEGMENT_EXISTS, "Já existe um troço entre "
                    + segment.fromCode() + " e " + segment.toCode() + ".");
        }
    }

    @Override
    public List<Segment> findAll() {
        return jdbc.query(SELECT + "ORDER BY from_code, to_code", JdbcSegmentRepository::map);
    }

    private static Segment map(ResultSet rs, int row) throws SQLException {
        return new Segment(rs.getString("from_code"), rs.getString("to_code"), rs.getInt("distance_meters"),
                rs.getInt("climb_meters"), rs.getInt("descent_meters"));
    }
}
