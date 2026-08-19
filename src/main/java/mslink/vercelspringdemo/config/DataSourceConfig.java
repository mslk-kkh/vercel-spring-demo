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
 * Builds the {@link DataSource} for whichever shape the Vercel Marketplace integration provided:
 * a password-bearing connection string, or discrete {@code PG*} variables authenticated with RDS
 * IAM. Defining this bean makes Spring Boot's own DataSource auto-configuration back off.
 *
 * <p>When neither is present the whole configuration is skipped, so the app still boots and the
 * index page can explain that no database is connected yet.
 */
@Configuration
@Conditional(PostgresConfiguredCondition.class)
public class DataSourceConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSourceConfig.class);

    @Bean
    DataSource dataSource(Environment environment, VercelOidcTokenSource oidcTokenSource) {
        HikariConfig config = new HikariConfig();

        String connectionStringVariable =
                PostgresConfiguredCondition.findConnectionStringVariable(environment);
        if (connectionStringVariable != null) {
            PostgresUrl url = PostgresUrl.parse(environment.getProperty(connectionStringVariable));
            log.info("Using Postgres from {} -> {}", connectionStringVariable, url.jdbcUrl());
            config.setJdbcUrl(url.jdbcUrl());
            config.setUsername(url.username());
            config.setPassword(url.password());
        } else {
            config.setDataSource(iamAuthDataSource(environment, oidcTokenSource));
            // The RDS auth token behind each connection expires after 15 minutes, so connections are
            // retired well before that and reopened with a freshly signed one.
            config.setMaxLifetime(600_000);
        }

        // Each Vercel Function instance is its own process, so keep per-instance pools small.
        config.setMaximumPoolSize(Integer.parseInt(environment.getProperty("DB_POOL_SIZE", "5")));
        config.setMinimumIdle(0);
        config.setIdleTimeout(30_000);
        // Opening a connection may involve an STS call and a token signature, so allow for more than
        // a plain TCP connect.
        config.setConnectionTimeout(20_000);
        // Critical on Vercel: with Hikari's default fail-fast, an unreachable database aborts
        // startup, the container exits without ever binding its port, and every request returns
        // INTERNAL_FUNCTION_INVOCATION_FAILED with no usable error. Connecting lazily instead lets
        // the container come up and surface the real failure on the page and in the logs.
        config.setInitializationFailTimeout(-1);
        return new HikariDataSource(config);
    }

    private static DataSource iamAuthDataSource(Environment environment,
            VercelOidcTokenSource oidcTokenSource) {
        String host = environment.getProperty("PGHOST");
        int port = Integer.parseInt(environment.getProperty("PGPORT", "5432"));
        String database = environment.getProperty("PGDATABASE", "postgres");
        String username = environment.getProperty("PGUSER", "postgres");
        String sslMode = environment.getProperty("PGSSLMODE", "require");
        String roleArn = environment.getProperty("AWS_ROLE_ARN");

        String jdbcUrl = "jdbc:postgresql://%s:%d/%s?sslmode=%s&prepareThreshold=0"
                .formatted(host, port, database, sslMode);
        log.info("Using RDS IAM authentication as {} via {} -> {}", username, roleArn, jdbcUrl);

        RdsIamAuthentication authentication = new RdsIamAuthentication(oidcTokenSource,
                AwsRegions.resolve(environment), roleArn, host, port, username);
        return new IamAuthDataSource(jdbcUrl, username, authentication);
    }
}
