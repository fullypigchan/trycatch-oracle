package com.app.trycatch.unit;

import com.app.trycatch.service.ai.AiRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AiRateLimiter unit tests — no Spring context, no DB.
 *
 * Key invariants:
 *  - Each IP allowed ≤ 20 calls per hour (PER_IP_LIMIT)
 *  - Total across all IPs ≤ 300 calls per hour (GLOBAL_LIMIT)
 *  - null IP maps to "unknown" and counts against that bucket
 *  - Different IPs are tracked independently
 */
@Tag("unit")
class AiRateLimiterTest {

    private static final int PER_IP_LIMIT = 20;
    private static final int GLOBAL_LIMIT = 300;

    private AiRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new AiRateLimiter();
    }

    @Test
    @DisplayName("first call always allowed")
    void tryAcquire_firstCall_returnsTrue() {
        assertThat(limiter.tryAcquire("1.2.3.4")).isTrue();
    }

    @Test
    @DisplayName("calls up to PER_IP_LIMIT from same IP all succeed")
    void tryAcquire_upToIpLimit_allSucceed() {
        for (int i = 0; i < PER_IP_LIMIT; i++) {
            assertThat(limiter.tryAcquire("10.0.0.1"))
                    .as("call #%d should be allowed", i + 1)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("call beyond PER_IP_LIMIT from same IP is rejected")
    void tryAcquire_exceedsIpLimit_returnsFalse() {
        for (int i = 0; i < PER_IP_LIMIT; i++) {
            limiter.tryAcquire("10.0.0.2");
        }

        boolean result = limiter.tryAcquire("10.0.0.2");

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("exhausted IP does not block a different IP")
    void tryAcquire_differentIps_trackedIndependently() {
        for (int i = 0; i < PER_IP_LIMIT; i++) {
            limiter.tryAcquire("exhausted-ip");
        }

        // Different IP should still be allowed
        assertThat(limiter.tryAcquire("fresh-ip")).isTrue();
    }

    @Test
    @DisplayName("null IP maps to 'unknown' bucket and is rate-limited")
    void tryAcquire_nullIp_treatedAsUnknown() {
        for (int i = 0; i < PER_IP_LIMIT; i++) {
            limiter.tryAcquire(null);
        }

        assertThat(limiter.tryAcquire(null)).isFalse();
    }

    @Test
    @DisplayName("calls up to GLOBAL_LIMIT from distinct IPs all succeed")
    void tryAcquire_upToGlobalLimit_allSucceed() {
        // Use one call per unique IP to hit the global counter without tripping IP limit
        for (int i = 0; i < GLOBAL_LIMIT; i++) {
            boolean allowed = limiter.tryAcquire("ip-" + i);
            assertThat(allowed).as("global call #%d should be allowed", i + 1).isTrue();
        }
    }

    @Test
    @DisplayName("call beyond GLOBAL_LIMIT from a new IP is rejected")
    void tryAcquire_exceedsGlobalLimit_returnsFalse() {
        for (int i = 0; i < GLOBAL_LIMIT; i++) {
            limiter.tryAcquire("ip-" + i);
        }

        // 301st call from a brand-new IP — global window exhausted
        boolean result = limiter.tryAcquire("brand-new-ip");

        assertThat(result).isFalse();
    }
}
