package mslink.vercelspringdemo.config;

import java.util.List;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Matches when the Vercel Marketplace integration has injected a Postgres connection string.
 * Different providers use different variable names, so all the known ones are accepted.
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
        return findVariable(context.getEnvironment()) != null;
    }

    /** Returns the name of the first variable that holds a connection string, or {@code null}. */
    static String findVariable(Environment environment) {
        return CONNECTION_STRING_VARIABLES.stream()
                .filter(name -> {
                    String value = environment.getProperty(name);
                    return value != null && !value.isBlank();
                })
                .findFirst()
                .orElse(null);
    }
}
