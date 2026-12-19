package ca.venn.velocity.limit;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("velocity.limits")
public record VelocityLimits(BigDecimal dailyAmount, BigDecimal weeklyAmount, int dailyCount) {

    public VelocityLimits {
        if (dailyAmount == null || dailyAmount.signum() <= 0
                || weeklyAmount == null || weeklyAmount.signum() <= 0
                || dailyCount <= 0) {
            throw new IllegalArgumentException("All velocity.limits values must be set and positive");
        }
    }
}
