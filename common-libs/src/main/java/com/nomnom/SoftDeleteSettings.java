package com.nomnom;

import java.time.Duration;

public final class SoftDeleteSettings {

    public static final Duration RETENTION_PERIOD = Duration.ofDays(14);
    private static final long DEFAULT_CLEANUP_INTERVAL_MS = 3_600_000;
    public static final String CLEANUP_INTERVAL_PROPERTY =
            "${app.deletion.cleanup-interval-ms:" + DEFAULT_CLEANUP_INTERVAL_MS + "}";

    private SoftDeleteSettings() {
    }
}
