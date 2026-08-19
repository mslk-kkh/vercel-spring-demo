package mslink.vercelspringdemo.user;

import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Reads the {@code users} table. The {@link JdbcTemplate} is optional so the app can still serve a
 * page before a Marketplace database has been connected to the project.
 */
@Repository
public class UserRepository {

    private static final RowMapper<User> ROW_MAPPER = (rs, rowNum) -> new User(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("email"),
            rs.getObject("created_at", java.time.OffsetDateTime.class));

    private final ObjectProvider<JdbcTemplate> jdbcTemplate;

    UserRepository(ObjectProvider<JdbcTemplate> jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isDatabaseConfigured() {
        return jdbcTemplate.getIfAvailable() != null;
    }

    public List<User> findAll() {
        JdbcTemplate template = jdbcTemplate.getIfAvailable();
        if (template == null) {
            throw new IllegalStateException("No database is connected to this deployment");
        }
        return template.query(
                "select id, name, email, created_at from users order by id", ROW_MAPPER);
    }

    /** Round-trips to the database so the index page can report the live connection state. */
    public String serverVersion() {
        JdbcTemplate template = jdbcTemplate.getIfAvailable();
        if (template == null) {
            return null;
        }
        return template.queryForObject("select version()", String.class);
    }
}
