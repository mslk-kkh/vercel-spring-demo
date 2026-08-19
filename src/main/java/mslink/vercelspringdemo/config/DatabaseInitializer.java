package mslink.vercelspringdemo.config;

import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/**
 * Applies {@code schema.sql} and {@code data.sql} on first use rather than during startup.
 *
 * <p>Two reasons it cannot run at startup on Vercel. A database problem during context refresh would
 * stop the container from ever binding its port, turning any error into an opaque
 * {@code INTERNAL_FUNCTION_INVOCATION_FAILED}. And with RDS IAM authentication there are no
 * credentials yet: the OIDC token needed to mint them only arrives with the first HTTP request.
 */
@Component
public class DatabaseInitializer {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private final ObjectProvider<DataSource> dataSource;
    private volatile boolean applied;

    DatabaseInitializer(ObjectProvider<DataSource> dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Runs the scripts once. A failure is left un-latched so the next request tries again, which
     * matters when the first attempt failed only because the database was briefly unreachable.
     */
    public synchronized void ensureInitialized() {
        if (applied) {
            return;
        }
        DataSource ds = dataSource.getIfAvailable();
        if (ds == null) {
            return;
        }
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new ClassPathResource("schema.sql"), new ClassPathResource("data.sql"));
        // The users table may already exist with constraints the demo seed does not satisfy.
        populator.setContinueOnError(true);
        populator.execute(ds);
        applied = true;
        log.info("Schema and seed data applied.");
    }
}
