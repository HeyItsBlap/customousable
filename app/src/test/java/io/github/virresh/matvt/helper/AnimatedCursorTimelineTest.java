package io.github.virresh.matvt.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

/**
 * Frame-cycle, duration, wrap-around and guard tests for the animated cursor
 * clock. Uses the real converted kirby step table (rates 7,10,7,7,10,7
 * jiffies over frames 0,1,0,2,3,2) so regressions in the offline conversion
 * contract surface here too.
 */
public class AnimatedCursorTimelineTest {

    // 7/10 jiffies at 60Hz, rounded like the offline converter.
    private static final long S = 117L;
    private static final long L = 167L;

    private static AnimatedCursorTimeline kirbyNormal() {
        return new AnimatedCursorTimeline(
                new int[]{0, 1, 0, 2, 3, 2},
                new long[]{S, L, S, S, L, S});
    }

    @Test
    public void cycleIsTheSumOfAuthoredDurations() {
        assertEquals(4 * S + 2 * L, kirbyNormal().cycleMs());
    }

    @Test
    public void framesFollowTheSequenceTable() {
        AnimatedCursorTimeline t = kirbyNormal();
        assertEquals(0, t.frameAt(0));
        assertEquals(0, t.frameAt(S - 1));
        assertEquals(1, t.frameAt(S));
        assertEquals(1, t.frameAt(S + L - 1));
        assertEquals(0, t.frameAt(S + L));
        assertEquals(3, t.frameAt(4 * S + L));
        assertEquals(2, t.frameAt(4 * S + 2 * L - 1));
    }

    @Test
    public void loopWrapsCleanlyOntoFrameZero() {
        AnimatedCursorTimeline t = kirbyNormal();
        long cycle = t.cycleMs();
        assertEquals(0, t.frameAt(cycle));
        assertEquals(t.frameAt(0), t.frameAt(3 * cycle));
        assertEquals(t.frameAt(S + 5), t.frameAt(cycle + S + 5));
    }

    @Test
    public void nextStepDelayMatchesAuthoredDurations() {
        AnimatedCursorTimeline t = kirbyNormal();
        assertEquals(S, t.delayToNextStepMs(0));
        assertEquals(1L, t.delayToNextStepMs(S - 1));
        assertEquals(L, t.delayToNextStepMs(S));
        // Last millisecond of the loop: 1ms left in the final step.
        assertEquals(1L, t.delayToNextStepMs(t.cycleMs() - 1));
    }

    @Test
    public void singleFrameTimelineNeverChanges() {
        AnimatedCursorTimeline t = new AnimatedCursorTimeline(
                new int[]{3}, new long[]{200L});
        assertEquals(200L, t.cycleMs());
        assertEquals(3, t.frameAt(0));
        assertEquals(3, t.frameAt(199));
        assertEquals(3, t.frameAt(200));
        assertEquals(3, t.frameAt(123456L));
        assertEquals(200L, t.delayToNextStepMs(0));
    }

    @Test
    public void negativeElapsedClampsToFirstFrame() {
        AnimatedCursorTimeline t = kirbyNormal();
        assertEquals(0, t.frameAt(-1));
        assertEquals(0, t.stepIndexAt(-9999L));
    }

    @Test
    public void rejectsEmptySteps() {
        try {
            new AnimatedCursorTimeline(new int[]{}, new long[]{});
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void rejectsMismatchedLengths() {
        try {
            new AnimatedCursorTimeline(new int[]{0, 1}, new long[]{100L});
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void rejectsNonPositiveDuration() {
        try {
            new AnimatedCursorTimeline(new int[]{0, 1}, new long[]{100L, 0L});
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void starScrollStridePreservesWallClock() {
        // Offline policy: 4 original 33ms steps -> one 133ms step.
        AnimatedCursorTimeline t = new AnimatedCursorTimeline(
                new int[]{0, 1}, new long[]{133L, 133L});
        assertEquals(266L, t.cycleMs());
        assertEquals(0, t.frameAt(0));
        assertEquals(1, t.frameAt(133L));
        assertEquals(0, t.frameAt(266L));
    }
}
