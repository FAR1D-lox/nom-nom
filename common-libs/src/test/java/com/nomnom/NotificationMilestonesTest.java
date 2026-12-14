package com.nomnom;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationMilestonesTest {

    @Test
    void includesOnlyOneThroughFiveAtEachDecimalScale() {
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L, 10L, 20L, 30L, 40L, 50L, 100L, 200L, 300L, 400L, 500L),
                NotificationMilestones.crossed(0, 999));
    }

    @Test
    void treatsTheCurrentCountAsInclusiveAndThePreviousCountAsExclusive() {
        assertEquals(List.of(10L), NotificationMilestones.crossed(9, 10));
        assertEquals(List.of(), NotificationMilestones.crossed(10, 11));
        assertEquals(List.of(), NotificationMilestones.crossed(10, 9));
        assertEquals(List.of(), NotificationMilestones.crossed(10, 10));
    }

    @Test
    void handlesTheLargestCounterWithoutOverflow() {
        assertEquals(List.of(5_000_000_000_000_000_000L),
                NotificationMilestones.crossed(4_999_999_999_999_999_999L, Long.MAX_VALUE));
    }
}
