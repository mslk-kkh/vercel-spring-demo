package mslink.vercelspringdemo.config;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.rds.RdsUtilities;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleWithWebIdentityRequest;
import software.amazon.awssdk.services.sts.model.Credentials;

/**
 * Produces the password used to connect to Vercel's AWS Marketplace Postgres.
 *
 * <p>There is no static password. Vercel's OIDC token is traded for temporary AWS credentials via
 * {@code sts:AssumeRoleWithWebIdentity}, and those credentials sign a short-lived RDS IAM
 * authentication token that Postgres accepts in place of a password.
 *
 * <p>RDS tokens are valid for 15 minutes; they are cached for slightly less so a connection is never
 * opened with an expired one.
 */
public class RdsIamAuthentication {

    private static final Logger log = LoggerFactory.getLogger(RdsIamAuthentication.class);
    private static final Duration TOKEN_REUSE_WINDOW = Duration.ofMinutes(10);

    private final VercelOidcTokenSource oidcTokenSource;
    private final Region region;
    private final String roleArn;
    private final String hostname;
    private final int port;
    private final String username;

    private volatile String cachedToken;
    private volatile Instant cachedUntil = Instant.MIN;

    public RdsIamAuthentication(VercelOidcTokenSource oidcTokenSource, Region region, String roleArn,
            String hostname, int port, String username) {
        this.oidcTokenSource = oidcTokenSource;
        this.region = region;
        this.roleArn = roleArn;
        this.hostname = hostname;
        this.port = port;
        this.username = username;
    }

    /** Returns a valid RDS auth token, reusing the cached one while it is still fresh. */
    public synchronized String authenticationToken() {
        if (cachedToken != null && Instant.now().isBefore(cachedUntil)) {
            return cachedToken;
        }
        cachedToken = generateToken();
        cachedUntil = Instant.now().plus(TOKEN_REUSE_WINDOW);
        return cachedToken;
    }

    private String generateToken() {
        Credentials credentials = assumeRole();
        StaticCredentialsProvider provider = StaticCredentialsProvider.create(
                AwsSessionCredentials.create(credentials.accessKeyId(), credentials.secretAccessKey(),
                        credentials.sessionToken()));

        RdsUtilities utilities = RdsUtilities.builder()
                .region(region)
                .credentialsProvider(provider)
                .build();
        String token = utilities.generateAuthenticationToken(builder -> builder
                .hostname(hostname)
                .port(port)
                .username(username));
        log.info("Generated an RDS IAM auth token for {}@{}:{} in {}.", username, hostname, port, region);
        return token;
    }

    private Credentials assumeRole() {
        // AssumeRoleWithWebIdentity is itself unsigned - the OIDC token is the proof of identity -
        // so the STS client must not look for ambient AWS credentials that do not exist here.
        try (StsClient sts = StsClient.builder()
                .region(region)
                .credentialsProvider(AnonymousCredentialsProvider.create())
                .build()) {
            return sts.assumeRoleWithWebIdentity(AssumeRoleWithWebIdentityRequest.builder()
                            .roleArn(roleArn)
                            .roleSessionName("vercel-spring-demo")
                            .webIdentityToken(oidcTokenSource.currentToken())
                            .build())
                    .credentials();
        }
    }
}
