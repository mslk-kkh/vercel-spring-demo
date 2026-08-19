package mslink.vercelspringdemo.config;

import org.springframework.core.env.Environment;
import software.amazon.awssdk.regions.Region;

/** Resolves which AWS region the database actually lives in. */
public final class AwsRegions {

    private AwsRegions() {
    }

    /**
     * Vercel overwrites {@code AWS_REGION} with the function's own execution region, so with
     * multi-region routing or failover it can point somewhere the database does not exist. The
     * region embedded in {@code AWS_RESOURCE_ARN} describes the database itself and is therefore
     * preferred; {@code AWS_REGION} is only a fallback.
     */
    public static Region resolve(Environment environment) {
        String fromArn = regionFromArn(environment.getProperty("AWS_RESOURCE_ARN"));
        if (fromArn != null) {
            return Region.of(fromArn);
        }
        String fromEnvironment = environment.getProperty("AWS_REGION");
        if (fromEnvironment != null && !fromEnvironment.isBlank()) {
            return Region.of(fromEnvironment);
        }
        throw new IllegalStateException("Cannot determine the AWS region: set AWS_REGION or "
                + "AWS_RESOURCE_ARN in the Vercel project.");
    }

    /** ARNs look like {@code arn:aws:rds:ap-northeast-2:123456789012:cluster:postgresql}. */
    static String regionFromArn(String arn) {
        if (arn == null || arn.isBlank()) {
            return null;
        }
        String[] parts = arn.split(":");
        return parts.length > 3 && !parts[3].isBlank() ? parts[3] : null;
    }
}
