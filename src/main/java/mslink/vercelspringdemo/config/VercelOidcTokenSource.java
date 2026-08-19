package mslink.vercelspringdemo.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Supplies the Vercel OIDC token that is exchanged for AWS credentials.
 *
 * <p>Vercel delivers this token differently depending on where the code runs: builds and local
 * development get the {@code VERCEL_OIDC_TOKEN} environment variable, but a running Vercel Function
 * receives it as the {@code x-vercel-oidc-token} request header instead. Connection pools open
 * connections on background threads with no request in scope, so the most recently seen header value
 * is cached here. Vercel reuses a token for up to 90 minutes against a 2 hour TTL, which leaves
 * plenty of margin for that reuse.
 */
@Component
public class VercelOidcTokenSource extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(VercelOidcTokenSource.class);
    private static final String HEADER = "x-vercel-oidc-token";

    private final AtomicReference<String> lastSeenToken = new AtomicReference<>();

    public VercelOidcTokenSource() {
        String fromEnvironment = System.getenv("VERCEL_OIDC_TOKEN");
        if (fromEnvironment != null && !fromEnvironment.isBlank()) {
            lastSeenToken.set(fromEnvironment);
            log.info("Seeded the OIDC token from VERCEL_OIDC_TOKEN.");
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String token = request.getHeader(HEADER);
        if (token != null && !token.isBlank()) {
            lastSeenToken.set(token);
        }
        filterChain.doFilter(request, response);
    }

    /**
     * @return the newest OIDC token
     * @throws IllegalStateException if none has been seen yet, which means neither the environment
     *     variable nor the request header was present
     */
    public String currentToken() {
        String token = lastSeenToken.get();
        if (token == null) {
            throw new IllegalStateException("No Vercel OIDC token available. Enable 'Secure backend "
                    + "access with OIDC federation' in the project's Security settings, or set "
                    + "VERCEL_OIDC_TOKEN locally with 'vercel env pull'.");
        }
        return token;
    }

    public boolean hasToken() {
        return lastSeenToken.get() != null;
    }
}
