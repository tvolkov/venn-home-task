package ca.venn.velocity.limit;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.stereotype.Component;

@Component
public class VelocityLimitPolicy {

    private final VelocityLimits limits;

    public VelocityLimitPolicy(VelocityLimits limits) {
        this.limits = limits;
    }

    public Optional<DeclineReason> evaluate(VelocityUsage usage, BigDecimal amount) {
        if (usage.dailyAmount().add(amount).compareTo(limits.dailyAmount()) > 0) {
            return Optional.of(DeclineReason.DAILY_AMOUNT_EXCEEDED);
        }
        if (usage.weeklyAmount().add(amount).compareTo(limits.weeklyAmount()) > 0) {
            return Optional.of(DeclineReason.WEEKLY_AMOUNT_EXCEEDED);
        }
        if (usage.dailyCount() >= limits.dailyCount()) {
            return Optional.of(DeclineReason.DAILY_COUNT_EXCEEDED);
        }
        return Optional.empty();
    }
}
