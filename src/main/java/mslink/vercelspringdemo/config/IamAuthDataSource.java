package mslink.vercelspringdemo.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import org.springframework.jdbc.datasource.AbstractDataSource;

/**
 * Opens physical connections using a freshly minted RDS IAM token as the password.
 *
 * <p>Hikari asks its underlying {@code DataSource} for every new physical connection, so putting the
 * token generation here means each connection is created with a currently valid credential without
 * the pool needing to know that the password rotates.
 */
public class IamAuthDataSource extends AbstractDataSource {

    private final String jdbcUrl;
    private final String username;
    private final RdsIamAuthentication authentication;

    public IamAuthDataSource(String jdbcUrl, String username, RdsIamAuthentication authentication) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.authentication = authentication;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return getConnection(username, authentication.authenticationToken());
    }

    @Override
    public Connection getConnection(String user, String password) throws SQLException {
        Properties properties = new Properties();
        properties.setProperty("user", user);
        properties.setProperty("password", password);
        return DriverManager.getConnection(jdbcUrl, properties);
    }
}
