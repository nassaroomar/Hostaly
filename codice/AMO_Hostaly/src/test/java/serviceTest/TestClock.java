package serviceTest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Mutable clock anchored to the SRS reference instant (20/11/2026 ore 10:00,
 * Europe/Rome): makes every temporal rule (R1, R5, R6) deterministic in tests.
 */
final class TestClock extends Clock {

    /** 20 November 2026, 09:00 UTC = 10:00 Europe/Rome. */
    static final Instant REFERENCE = Instant.parse("2026-11-20T09:00:00Z");

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");

    private Instant now;

    TestClock() {
        this(REFERENCE);
    }

    TestClock(Instant now) {
        this.now = now;
    }

    void set(Instant now) {
        this.now = now;
    }

    void advance(Duration duration) {
        this.now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
        return ZONE;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return now;
    }
}
