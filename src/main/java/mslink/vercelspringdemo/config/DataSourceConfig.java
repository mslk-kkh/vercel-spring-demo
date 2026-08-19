package mslink.vercelspringdemo.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Builds the {@link DataSource} from whatever connection-string variable the Vercel Marketplace
 * integration happened to inject. Defining this bean makes Spring Boot's own DataSource
 * auto-configuration back off.
 *
 * <p>When no connection string is present the whole configuration is skipped, so the app still
 * boots and the index page can explain that no database is connected yet.
 */
@Configuration
@Conditional(PostgresConfiguredCondition.class)
public class DataSourceConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSourceConfig.class);

    @Bean
    DataSource dataSource(Environment environment) {
        String variable = PostgresConfiguredCondition.findVariable(environment);
        PostgresUrl url = PostgresUrl.parse(environment.getProperty(variable));
        log.info("Using Postgres from {} -> {}", variable, url.jdbcUrl());

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url.jdbcUrl());
        config.setUsername(url.username());
        config.setPassword(url.password());
        // Each Vercel Function instance is its own process, so keep per-instance pools small.
        config.setMaximumPoolSize(Integer.parseInt(environment.getProperty("DB_POOL_SIZE", "5")));
        config.setMinimumIdle(0);
        config.setIdleTimeout(30_000);
        config.setConnectionTimeout(10_000);
        // Critical on Vercel: with Hikari's default fail-fast, an unreachable database aborts
        // startup, the container exits without ever binding its port, and every request returns
        // INTERNAL_FUNCTION_INVOCATION_FAILED with no usable error. Connecting lazily instead lets
        // the container come up and surface the real failure on the page and in the logs.
        config.setInitializationFailTimeout(-1);
        return new HikariDataSource(config);
    }
}
