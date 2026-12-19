package ca.venn.velocity.load;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import ca.venn.velocity.limit.VelocityUsage;
import ca.venn.velocity.limit.VelocityWindow;

public interface LoadAttemptRepository extends JpaRepository<LoadAttempt, Long> {

    boolean existsByCustomerIdAndLoadId(String customerId, String loadId);

    default VelocityUsage findUsage(String customerId, VelocityWindow window) {
        return findUsage(customerId, window.dayStart(), window.dayEnd(), window.weekStart(), window.weekEnd());
    }

    @Query("""
            select new ca.venn.velocity.limit.VelocityUsage(
                coalesce(sum(case when a.attemptedAt >= :dayStart and a.attemptedAt < :dayEnd
                                  then a.amount end), 0bd),
                coalesce(sum(a.amount), 0bd),
                count(case when a.attemptedAt >= :dayStart and a.attemptedAt < :dayEnd then 1 end))
            from LoadAttempt a
            where a.customerId = :customerId
              and a.accepted = true
              and a.attemptedAt >= :weekStart and a.attemptedAt < :weekEnd
            """)
    VelocityUsage findUsage(String customerId, Instant dayStart, Instant dayEnd, Instant weekStart, Instant weekEnd);
}
