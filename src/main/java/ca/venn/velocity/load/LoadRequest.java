package ca.venn.velocity.load;

import java.math.BigDecimal;
import java.time.Instant;

public record LoadRequest(String loadId, String customerId, BigDecimal amount, Instant time) {
}
