package ca.venn.velocity.limit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VelocityLimitPolicyTest {

    private final VelocityLimitPolicy policy = new VelocityLimitPolicy(
            new VelocityLimits(new BigDecimal("5000.00"), new BigDecimal("20000.00"), 3));

    @ParameterizedTest(name = "day={0} week={1} count={2} amount={3} -> {4}")
    @CsvSource({
            "0,       0,        0, 5000.00,",
            "0,       0,        0, 5000.01, DAILY_AMOUNT_EXCEEDED",
            "4999.99, 4999.99,  1, 0.01,",
            "4999.99, 4999.99,  1, 0.02,    DAILY_AMOUNT_EXCEEDED",
            "0,       15000.00, 0, 5000.00,",
            "0,       15000.01, 0, 5000.00, WEEKLY_AMOUNT_EXCEEDED",
            "3.00,    3.00,     2, 1.00,",
            "3.00,    3.00,     3, 1.00,    DAILY_COUNT_EXCEEDED",
            "5000.00, 20000.00, 3, 1.00,    DAILY_AMOUNT_EXCEEDED",
            "0,       20000.00, 3, 1.00,    WEEKLY_AMOUNT_EXCEEDED"
    })
    void evaluatesLimits(BigDecimal daily, BigDecimal weekly, long count, BigDecimal amount, DeclineReason expected) {
        assertThat(policy.evaluate(new VelocityUsage(daily, weekly, count), amount).orElse(null)).isEqualTo(expected);
    }

    @Test
    void rejectsMissingOrNonPositiveConfiguration() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VelocityLimits(null, new BigDecimal("20000.00"), 3));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VelocityLimits(new BigDecimal("5000.00"), new BigDecimal("20000.00"), 0));
    }
}
