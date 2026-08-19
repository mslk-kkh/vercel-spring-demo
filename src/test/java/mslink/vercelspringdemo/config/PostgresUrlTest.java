package mslink.vercelspringdemo.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PostgresUrlTest {

    @Test
    void parsesNeonStyleConnectionString() {
        PostgresUrl url = PostgresUrl.parse(
                "postgres://neondb_owner:npg_secret@ep-cool-1.eu-central-1.aws.neon.tech/neondb?sslmode=require");

        assertThat(url.username()).isEqualTo("neondb_owner");
        assertThat(url.password()).isEqualTo("npg_secret");
        assertThat(url.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://ep-cool-1.eu-central-1.aws.neon.tech/neondb?sslmode=require&prepareThreshold=0");
    }

    @Test
    void keepsExplicitPortAndDecodesPassword() {
        PostgresUrl url = PostgresUrl.parse(
                "postgresql://user:p%40ss%3Aword@db.example.com:6543/appdb?sslmode=require&channel_binding=require");

        assertThat(url.password()).isEqualTo("p@ss:word");
        assertThat(url.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://db.example.com:6543/appdb"
                        + "?sslmode=require&channel_binding=require&prepareThreshold=0");
    }

    @Test
    void defaultsSslModeWhenQueryIsAbsent() {
        PostgresUrl url = PostgresUrl.parse("postgres://user:pass@db.example.com/appdb");

        assertThat(url.jdbcUrl())
                .isEqualTo("jdbc:postgresql://db.example.com/appdb?sslmode=require&prepareThreshold=0");
    }

    @Test
    void redactsCredentials() {
        assertThat(PostgresUrl.redact("postgres://user:pass@db.example.com/appdb"))
                .isEqualTo("postgres://***@db.example.com/appdb");
    }
}
