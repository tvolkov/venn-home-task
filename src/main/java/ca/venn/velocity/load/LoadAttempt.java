package ca.venn.velocity.load;

import java.math.BigDecimal;
import java.time.Instant;

import ca.venn.velocity.limit.DeclineReason;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "load_attempt")
public class LoadAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String customerId;
    private String loadId;
    private BigDecimal amount;
    private Instant attemptedAt;
    private boolean accepted;

    @Enumerated(EnumType.STRING)
    private DeclineReason declineReason;

    protected LoadAttempt() {
    }

    public LoadAttempt(LoadDecision decision) {
        this.customerId = decision.request().customerId();
        this.loadId = decision.request().loadId();
        this.amount = decision.request().amount();
        this.attemptedAt = decision.request().time();
        this.accepted = decision.accepted();
        this.declineReason = decision.declineReason().orElse(null);
    }

    public boolean isAccepted() {
        return accepted;
    }

    public DeclineReason getDeclineReason() {
        return declineReason;
    }
}
