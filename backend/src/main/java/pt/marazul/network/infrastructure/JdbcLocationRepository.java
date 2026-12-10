package pt.marazul.network.infrastructure;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pt.marazul.network.application.LocationRepository;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.LocationKind;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
class JdbcLocationRepository implements LocationRepository {
    private static final String SELECT =
            "SELECT code, name, kind, latitude, longitude, docks FROM network_location ";

    private final JdbcTemplate jdbc;

    JdbcLocationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean exists(String code) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM network_location WHERE code = ?",
                Integer.class, code);
        return count != null && count > 0;
    }

    @Override
    public Optional<Location> findByCode(String code) {
        return jdbc.query(SELECT + "WHERE code = ?", JdbcLocationRepository::map, code).stream().findFirst();
    }

    @Override
    public Optional<Location> lockByCode(String code) {
        return jdbc.query(SELECT + "WHERE code = ? FOR UPDATE", JdbcLocationRepository::map, code).stream().findFirst();
    }

    @Override
    public void save(Location location) {
        try {
            jdbc.update("""
                    INSERT INTO network_location (code, name, kind, latitude, longitude, docks)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, location.code(), location.name(), location.kind().name(), location.latitude(),
                    location.longitude(), location.docks());
        } catch (DuplicateKeyException exception) {
            throw new BusinessRuleConflict(LocationService.LOCATION_EXISTS,
                    "Já existe um local com o código " + location.code() + ".");
        }
    }

    @Override
    public void update(Location location) {
        jdbc.update("""
                UPDATE network_location SET name = ?, kind = ?, latitude = ?, longitude = ?, docks = ?
                WHERE code = ?
                """, location.name(), location.kind().name(), location.latitude(), location.longitude(),
                location.docks(), location.code());
    }

    @Override
    public List<Location> findAll() {
        return jdbc.query(SELECT + "ORDER BY kind, name", JdbcLocationRepository::map);
    }

    private static Location map(ResultSet rs, int row) throws SQLException {
        return new Location(rs.getString("code"), rs.getString("name"), LocationKind.valueOf(rs.getString("kind")),
                rs.getDouble("latitude"), rs.getDouble("longitude"), rs.getObject("docks", Integer.class));
    }
}
