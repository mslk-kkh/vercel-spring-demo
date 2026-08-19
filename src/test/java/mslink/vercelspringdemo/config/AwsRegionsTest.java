package mslink.vercelspringdemo.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import software.amazon.awssdk.regions.Region;

class AwsRegionsTest {

    @Test
    void readsRegionFromResourceArn() {
        assertThat(AwsRegions.regionFromArn(
                "arn:aws:rds:ap-northeast-2:116307287230:cluster:postgresql"))
                .isEqualTo("ap-northeast-2");
    }

    @Test
    void ignoresBlankOrMalformedArns() {
        assertThat(AwsRegions.regionFromArn(null)).isNull();
        assertThat(AwsRegions.regionFromArn("")).isNull();
        assertThat(AwsRegions.regionFromArn("arn:aws:rds")).isNull();
    }

    @Test
    void prefersTheResourceArnOverTheFunctionRegion() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("AWS_RESOURCE_ARN", "arn:aws:rds:ap-northeast-2:1:cluster:postgresql")
                // Vercel overwrites AWS_REGION with the function's execution region.
                .withProperty("AWS_REGION", "us-east-1");

        assertThat(AwsRegions.resolve(environment)).isEqualTo(Region.of("ap-northeast-2"));
    }

    @Test
    void fallsBackToAwsRegionWhenNoArnIsPresent() {
        MockEnvironment environment = new MockEnvironment().withProperty("AWS_REGION", "ap-northeast-2");

        assertThat(AwsRegions.resolve(environment)).isEqualTo(Region.of("ap-northeast-2"));
    }
}
