package mslink.vercelspringdemo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;

/**
 * {@link DataSourceAutoConfiguration} is excluded because the connection string comes from a Vercel
 * Marketplace variable rather than {@code spring.datasource.url}; see
 * {@link mslink.vercelspringdemo.config.DataSourceConfig}. Excluding it also lets the app boot with
 * no database attached, which is the state right after the first deploy.
 */
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class VercelSpringDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(VercelSpringDemoApplication.class, args);
    }

}
