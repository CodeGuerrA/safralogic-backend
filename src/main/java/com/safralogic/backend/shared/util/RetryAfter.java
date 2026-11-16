package com.safralogic.backend.shared.util;

import java.time.Duration;

/** A conta do cabeçalho Retry-After numa fonte só: segundos inteiros, arredondados para cima, nunca menos que 1. */
public final class RetryAfter {

    private RetryAfter() {
    }

    public static long seconds(Duration wait) {
        return Math.max(1, wait.plusMillis(999).toSeconds());
    }
}
