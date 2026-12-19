package ca.venn.velocity.load;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.venn.velocity.limit.VelocityLimitPolicy;
import ca.venn.velocity.limit.VelocityUsage;
import ca.venn.velocity.limit.VelocityWindow;

@Service
public class LoadService {

    private static final Logger log = LoggerFactory.getLogger(LoadService.class);

    private final LoadAttemptRepository attempts;
    private final VelocityLimitPolicy policy;

    public LoadService(LoadAttemptRepository attempts, VelocityLimitPolicy policy) {
        this.attempts = attempts;
        this.policy = policy;
    }

    /**
     * Accepts or declines a load and stores the attempt.
     * Not safe for concurrent calls for the same customer: the check and the insert are separate steps.
     *
     * @return the decision, or empty if this load ID was already seen for the customer
     */
    @Transactional
    public Optional<LoadDecision> process(LoadRequest request) {
        if (attempts.existsByCustomerIdAndLoadId(request.customerId(), request.loadId())) {
            log.info("Duplicate ignored: customer={} load={}", request.customerId(), request.loadId());
            return Optional.empty();
        }

        VelocityUsage usage = attempts.findUsage(request.customerId(), VelocityWindow.containing(request.time()));
        LoadDecision decision = new LoadDecision(request, policy.evaluate(usage, request.amount()));
        attempts.save(new LoadAttempt(decision));

        decision.declineReason().ifPresentOrElse(
                reason -> log.info("Load declined: customer={} load={} reason={}",
                        request.customerId(), request.loadId(), reason),
                () -> log.debug("Load accepted: customer={} load={}", request.customerId(), request.loadId()));
        return Optional.of(decision);
    }
}
