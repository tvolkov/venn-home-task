package ca.venn.velocity.file;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import ca.venn.velocity.load.LoadDecision;

@JsonPropertyOrder({"id", "customer_id", "accepted"})
record LoadResponse(String id, @JsonProperty("customer_id") String customerId, boolean accepted) {

    static LoadResponse of(LoadDecision decision) {
        return new LoadResponse(decision.request().loadId(), decision.request().customerId(), decision.accepted());
    }
}
