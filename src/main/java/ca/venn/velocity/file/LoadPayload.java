package ca.venn.velocity.file;

import com.fasterxml.jackson.annotation.JsonProperty;

record LoadPayload(
        String id,
        @JsonProperty("customer_id") String customerId,
        @JsonProperty("load_amount") String loadAmount,
        String time) {
}
