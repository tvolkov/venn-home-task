package ca.venn.velocity.load;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import ca.venn.velocity.limit.DeclineReason;
import ca.venn.velocity.limit.VelocityLimitPolicy;
import ca.venn.velocity.limit.VelocityLimits;

@DataJpaTest
@Import({LoadService.class, VelocityLimitPolicy.class})
@EnableConfigurationProperties(VelocityLimits.class)
class LoadServiceTest {

    private static final String MONDAY = "2000-01-03";

    @Autowired
    private LoadService service;

    @Autowired
    private LoadAttemptRepository attempts;

    private int nextId = 1;

    @Test
    void declinesSecondLoadOverDailyAmount() {
        assertAccepted(load("3000.00", MONDAY + "T10:00:00Z"));
        assertDeclined(load("3000.00", MONDAY + "T11:00:00Z"), DeclineReason.DAILY_AMOUNT_EXCEEDED);
    }

    @Test
    void acceptsExactlyTheDailyAmount() {
        assertAccepted(load("4999.99", MONDAY + "T10:00:00Z"));
        assertAccepted(load("0.01", MONDAY + "T11:00:00Z"));
        assertDeclined(load("0.01", MONDAY + "T12:00:00Z"), DeclineReason.DAILY_AMOUNT_EXCEEDED);
    }

    @Test
    void declinesFourthLoadOfTheDay() {
        for (int hour = 10; hour < 13; hour++) {
            assertAccepted(load("400.00", MONDAY + "T" + hour + ":00:00Z"));
        }
        assertDeclined(load("400.00", MONDAY + "T13:00:00Z"), DeclineReason.DAILY_COUNT_EXCEEDED);
    }

    @Test
    void declinedLoadsUseNeitherCountNorAmount() {
        for (int hour = 10; hour < 14; hour++) {
            assertDeclined(load("5000.01", MONDAY + "T" + hour + ":00:00Z"), DeclineReason.DAILY_AMOUNT_EXCEEDED);
        }
        assertAccepted(load("5000.00", MONDAY + "T14:00:00Z"));
    }

    @Test
    void dailyLimitsResetAtMidnightUtc() {
        assertAccepted(load("5000.00", "2000-01-03T23:59:59Z"));
        assertAccepted(load("5000.00", "2000-01-04T00:00:00Z"));
    }

    @Test
    void weeklyLimitIsInclusiveAndResetsOnMonday() {
        for (int day = 3; day < 7; day++) {
            assertAccepted(load("5000.00", "2000-01-0" + day + "T12:00:00Z"));
        }
        assertDeclined(load("0.01", "2000-01-09T23:59:59Z"), DeclineReason.WEEKLY_AMOUNT_EXCEEDED);
        assertAccepted(load("5000.00", "2000-01-10T00:00:00Z"));
    }

    @Test
    void weekContinuesAcrossTheNewYear() {
        for (int day = 28; day < 32; day++) {
            assertAccepted(load("5000.00", "1999-12-" + day + "T12:00:00Z"));
        }
        assertDeclined(load("0.01", "2000-01-01T12:00:00Z"), DeclineReason.WEEKLY_AMOUNT_EXCEEDED);
    }

    @Test
    void customersHaveIndependentLimitsAndLoadIds() {
        assertAccepted(service.process(request("1", "alice", "5000.00", MONDAY + "T10:00:00Z")));
        assertAccepted(service.process(request("1", "bob", "5000.00", MONDAY + "T10:00:00Z")));
    }

    @Test
    void ignoresRepeatedLoadIdEvenWhenTheFirstAttemptWasDeclined() {
        assertDeclined(service.process(request("1", "alice", "5000.01", MONDAY + "T10:00:00Z")),
                DeclineReason.DAILY_AMOUNT_EXCEEDED);

        assertThat(service.process(request("1", "alice", "10.00", "2000-01-30T10:00:00Z"))).isEmpty();
        assertThat(attempts.findAll()).singleElement().satisfies(attempt -> {
            assertThat(attempt.isAccepted()).isFalse();
            assertThat(attempt.getDeclineReason()).isEqualTo(DeclineReason.DAILY_AMOUNT_EXCEEDED);
        });
    }

    @Test
    void databaseRejectsDuplicatesAsLastLineOfDefence() {
        LoadDecision decision = new LoadDecision(
                request("1", "alice", "10.00", MONDAY + "T10:00:00Z"), Optional.empty());
        attempts.saveAndFlush(new LoadAttempt(decision));

        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> attempts.saveAndFlush(new LoadAttempt(decision)));
    }

    private Optional<LoadDecision> load(String amount, String time) {
        return service.process(request(String.valueOf(nextId++), "alice", amount, time));
    }

    private static LoadRequest request(String loadId, String customerId, String amount, String time) {
        return new LoadRequest(loadId, customerId, new BigDecimal(amount), Instant.parse(time));
    }

    private static void assertAccepted(Optional<LoadDecision> decision) {
        assertThat(decision).get().extracting(LoadDecision::declineReason).isEqualTo(Optional.empty());
    }

    private static void assertDeclined(Optional<LoadDecision> decision, DeclineReason reason) {
        assertThat(decision).get().extracting(LoadDecision::declineReason).isEqualTo(Optional.of(reason));
    }
}
