package com.nomnom;

public interface NotificationCounterChange {
    Long getUserId();
    long getPreviousCount();
    long getCurrentCount();
}
