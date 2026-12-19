package ca.venn.velocity.limit;

import java.math.BigDecimal;

public record VelocityUsage(BigDecimal dailyAmount, BigDecimal weeklyAmount, long dailyCount) {
}
