package com.nomnom;

import java.util.ArrayList;
import java.util.List;

public final class NotificationMilestones {

    private NotificationMilestones() {
    }

    public static List<Long> crossed(long previous, long current) {
        if (current <= previous) {
            return List.of();
        }
        List<Long> milestones = new ArrayList<>();
        for (long place = 1; place <= current; place *= 10) {
            long maxDigit = Math.min(5, current / place);
            for (long digit = 1; digit <= maxDigit; digit++) {
                long threshold = digit * place;
                if (threshold > previous) {
                    milestones.add(threshold);
                }
            }
            if (place > Long.MAX_VALUE / 10) {
                break;
            }
        }
        return milestones;
    }
}
