package ca.venn.velocity.load;

import java.util.Optional;

import ca.venn.velocity.limit.DeclineReason;

public record LoadDecision(LoadRequest request, Optional<DeclineReason> declineReason) {

    public boolean accepted() {
        return declineReason.isEmpty();
    }
}
