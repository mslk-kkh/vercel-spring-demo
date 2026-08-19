package mslink.vercelspringdemo.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Vercel Marketplace providers (Neon, Supabase, Prisma Postgres, ...) inject a libpq-style
 * connection string such as
 *
 * <pre>postgres://user:pass@ep-xxx.eu-central-1.aws.neon.tech/neondb?sslmode=require</pre>
 *
 * The JDBC driver cannot consume that directly, so we split it into a {@code jdbc:postgresql://}
 * URL plus separate credentials.
 *
 * @param jdbcUrl  driver-ready URL, credentials stripped out
 * @param username user parsed from the userinfo part
 * @param password password parsed from the userinfo part
 */
public record PostgresUrl(String jdbcUrl, String username, String password) {

    public static PostgresUrl parse(String connectionString) {
        URI uri = URI.create(connectionString.trim());

        String userInfo = uri.getUserInfo();
        if (userInfo == null) {
            throw new IllegalArgumentException("Postgres URL is missing credentials: " + redact(connectionString));
        }
        int separator = userInfo.indexOf(':');
        String username = decode(separator < 0 ? userInfo : userInfo.substring(0, separator));
        String password = separator < 0 ? "" : decode(userInfo.substring(separator + 1));

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
        if (uri.getPort() != -1) {
            jdbcUrl.append(':').append(uri.getPort());
        }
        jdbcUrl.append(uri.getPath() == null || uri.getPath().isEmpty() ? "/postgres" : uri.getPath());

        String query = uri.getQuery();
        jdbcUrl.append('?').append(query == null || query.isEmpty() ? "sslmode=require" : query);

        // Marketplace Postgres is usually fronted by PgBouncer in transaction mode, which cannot
        // hold server-side prepared statements between transactions. Disabling them keeps the
        // pooled connection string usable.
        jdbcUrl.append("&prepareThreshold=0");

        return new PostgresUrl(jdbcUrl.toString(), username, password);
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    /** Strips credentials so a bad value can be logged without leaking the password. */
    static String redact(String connectionString) {
        int at = connectionString.indexOf('@');
        int schemeEnd = connectionString.indexOf("//");
        if (at < 0 || schemeEnd < 0 || at < schemeEnd) {
            return "<unparseable>";
        }
        return connectionString.substring(0, schemeEnd + 2) + "***" + connectionString.substring(at);
    }
}
