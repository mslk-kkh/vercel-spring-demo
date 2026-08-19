package mslink.vercelspringdemo.config;

import java.util.List;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Matches when the Vercel Marketplace integration has configured a Postgres database, in either of
 * the two shapes it uses:
 *
 * <ul>
 *   <li>a ready-made connection string with an embedded password (Neon, Supabase, ...)
 *   <li>discrete {@code PG*} variables plus {@code AWS_ROLE_ARN}, where there is no password at all
 *       and access is granted through RDS IAM authentication (AWS Aurora/RDS)
 * </ul>
 */
public class PostgresConfiguredCondition implements Condition {

    /** Checked in order; the pooled URLs come first because Vercel scales instances horizontally. */
    static final List<String> CONNECTION_STRING_VARIABLES = List.of(
            "DATABASE_URL",
            "POSTGRES_URL",
            "DATABASE_URL_UNPOOLED",
            "POSTGRES_URL_NON_POOLING");

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Environment environment = context.getEnvironment();
        return findConnectionStringVariable(environment) != null || usesIamAuthentication(environment);
    }

    /** Returns the name of the first variable that holds a connection string, or {@code null}. */
    static String findConnectionStringVariable(Environment environment) {
        return CONNECTION_STRING_VARIABLES.stream()
                .filter(name -> hasText(environment.getProperty(name)))
                .findFirst()
                .orElse(null);
    }

    /** AWS Marketplace Postgres supplies a host and a role to assume, but never a password. */
    static boolean usesIamAuthentication(Environment environment) {
        return hasText(environment.getProperty("PGHOST"))
                && hasText(environment.getProperty("AWS_ROLE_ARN"));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
