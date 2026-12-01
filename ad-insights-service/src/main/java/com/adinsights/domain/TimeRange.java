package com.adinsights.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Half open: includes 'from', excludes 'to'. */
public record TimeRange(Instant from, Instant to) {

    public TimeRange {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!from.isBefore(to)) {
            throw new InvalidQueryException("'from' must be earlier than 'to'");
        }
    }

    public Duration length() {
        return Duration.between(from, to);
    }

    /** Data is stored in 1 minute buckets, so anything finer than that has no meaning. */
    public TimeRange truncatedToMinutes() {
        return new TimeRange(from.truncatedTo(ChronoUnit.MINUTES), to.truncatedTo(ChronoUnit.MINUTES));
    }
}
