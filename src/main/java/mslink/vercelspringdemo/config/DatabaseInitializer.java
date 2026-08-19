package mslink.vercelspringdemo.config;

import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/**
 * Runs {@code schema.sql} and {@code data.sql} after the web server is already listening, and never
 * lets a database problem take the process down.
 *
 * <p>Spring Boot's built-in {@code spring.sql.init} runs during context refresh, so on Vercel an
 * unreachable database would stop the container from ever binding its port — the request then fails
 * with {@code INTERNAL_FUNCTION_INVOCATION_FAILED} and no diagnosable error. Doing it here means the
 * app always starts and the index page can report what actually went wrong.
 */
@Component
public class DatabaseInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private final ObjectProvider<DataSource> dataSource;

    DatabaseInitializer(ObjectProvider<DataSource> dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        DataSource ds = dataSource.getIfAvailable();
        if (ds == null) {
            log.warn("No DataSource configured; skipping schema and seed data.");
            return;
        }
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new ClassPathResource("schema.sql"), new ClassPathResource("data.sql"));
        // The users table may already exist with constraints the demo seed does not satisfy.
        populator.setContinueOnError(true);
        try {
            populator.execute(ds);
            log.info("Schema and seed data applied.");
        } catch (RuntimeException e) {
            log.error("Could not initialize the database. The app will keep serving and report the "
                    + "error on the index page.", e);
        }
    }
}
