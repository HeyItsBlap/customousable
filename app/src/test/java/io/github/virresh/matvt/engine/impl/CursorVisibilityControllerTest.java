package io.github.virresh.matvt.engine.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic tests for the cursor idle-hide lifecycle.
 *
 * <p>The fake host is both the visibility sink and a virtual-time scheduler, so
 * these tests reproduce the old early-hide failure and then verify the fixed
 * sequence without sleeping on a device.</p>
 */
public class CursorVisibilityControllerTest {

    @Test
    public void regularModeHidesThirtySecondsAfterLastActivity() {
        FakeHost host = new FakeHost();
        CursorVisibilityController controller = new CursorVisibilityController(host);

        controller.onMouseEnabled();
        assertTrue(controller.isVisible());
        assertEquals("enabling mouse mode alone must not start an idle timer",
                0, host.pendingCount());

        // Hold a D-pad direction for 60 s: one activity every 50 ms. The old
        // detachPreviousTimer() path posted an uncancellable hide on every
        // repeat; the fixed controller must keep only the latest one.
        for (int i = 0; i <= 1200; i++) {
            host.advanceTo(i * 50L);
            controller.onActivity();
        }
        assertEquals(1, host.pendingCount());
        assertEquals(90_000L, host.onlyPendingDueTime());

        host.advanceTo(89_999L);
        assertTrue("cursor must not disappear during the fresh 30 s window",
                controller.isVisible());
        host.advanceTo(90_000L);
        assertFalse("idle hide fires 30 s after the last activity",
                controller.isVisible());
    }

    @Test
    public void replacedCallbackCanNeverHideTheCursor() {
        FakeHost host = new FakeHost();
        CursorVisibilityController controller = new CursorVisibilityController(host);

        controller.onMouseEnabled();
        controller.onActivity();
        Runnable first = host.onlyPending();
        controller.onActivity();
        Runnable second = host.onlyPending();

        assertNotNull(first);
        assertNotNull(second);
        assertSame("the second activity must replace the pending callback", second,
                host.onlyPending());

        // Simulate a callback that already escaped removeCallbacks(): its
        // identity no longer matches the pending task, so it must be a no-op.
        first.run();
        assertTrue(controller.isVisible());
        assertSame(second, host.onlyPending());

        host.advanceTo(30_000L);
        assertFalse(controller.isVisible());
    }

    @Test
    public void scrollModeStaysVisibleBeyondTheRegularTimeout() {
        FakeHost host = new FakeHost();
        CursorVisibilityController controller = new CursorVisibilityController(host);

        controller.onMouseEnabled();
        controller.onActivity();
        assertEquals(1, host.pendingCount());

        controller.onScrollModeChanged(true);
        assertTrue(controller.isScrollMode());
        assertTrue(controller.isVisible());
        assertEquals("scroll mode must cancel the regular idle timer",
                0, host.pendingCount());

        host.advanceTo(120_000L);
        assertTrue("scroll cursor stays visible while scroll mode is active",
                controller.isVisible());
        assertEquals(0, host.pendingCount());
    }

    @Test
    public void leavingScrollModeStartsAFreshRegularTimeout() {
        FakeHost host = new FakeHost();
        CursorVisibilityController controller = new CursorVisibilityController(host);

        controller.onMouseEnabled();
        controller.onScrollModeChanged(true);
        host.advanceTo(60_000L);
        assertTrue(controller.isVisible());

        controller.onScrollModeChanged(false);
        assertFalse(controller.isScrollMode());
        assertTrue(controller.isVisible());
        assertEquals(1, host.pendingCount());
        assertEquals(90_000L, host.onlyPendingDueTime());

        host.advanceTo(89_999L);
        assertTrue(controller.isVisible());
        host.advanceTo(90_000L);
        assertFalse(controller.isVisible());
    }

    @Test
    public void mouseOffHidesAndCancelsEverything() {
        FakeHost host = new FakeHost();
        CursorVisibilityController controller = new CursorVisibilityController(host);

        controller.onMouseEnabled();
        controller.onScrollModeChanged(true);
        assertTrue(controller.isVisible());

        controller.onMouseDisabled();
        assertFalse(controller.isVisible());
        assertFalse(controller.isScrollMode());
        assertEquals(0, host.pendingCount());

        host.advanceTo(120_000L);
        assertFalse("a disabled mouse must never be shown by delayed work",
                controller.isVisible());

        controller.onActivity();
        assertFalse(controller.isVisible());
        controller.onScrollModeChanged(true);
        assertFalse("scroll mode requires mouse mode", controller.isVisible());
        assertFalse(controller.isScrollMode());
    }

    @Test
    public void shutdownCancelsAndHides() {
        FakeHost host = new FakeHost();
        CursorVisibilityController controller = new CursorVisibilityController(host);

        controller.onMouseEnabled();
        controller.onActivity();
        controller.shutdown();

        assertFalse(controller.isVisible());
        assertFalse(controller.isMouseEnabled());
        assertEquals(0, host.pendingCount());
        host.advanceTo(60_000L);
        assertFalse(controller.isVisible());
    }

    /**
     * Regression model of the old engine (catfork.3): every movement repeat
     * called detachPreviousTimer(), which posted a 30 s hide and then replaced
     * the only reference to it with the next repeat runnable. After a long
     * held movement, the queued hides fire immediately after release.
     */
    @Test
    public void legacyOrphanedHidePatternReproducesImmediateDisappearance() {
        FakeHost legacyScheduler = new FakeHost();
        boolean[] legacyVisible = {true};
        long releaseAt = 60_000L;

        for (long pressAt = 0; pressAt <= releaseAt; pressAt += 50L) {
            final Runnable orphanedHide = () -> legacyVisible[0] = false;
            legacyScheduler.postAt(pressAt + CursorVisibilityController.IDLE_HIDE_TIMEOUT_MS,
                    orphanedHide);
        }

        // The last repeat made the cursor visible; releasing stops the repeat
        // loop. Orphaned hides due at 60,000 ms then run with nothing to
        // reappear afterwards.
        legacyVisible[0] = true;
        legacyScheduler.advanceTo(releaseAt + 50L);
        assertFalse("old orphaned callbacks hide the cursor immediately after release",
                legacyVisible[0]);
    }

    private static final class FakeHost implements CursorVisibilityController.Host {
        private final List<ScheduledTask> tasks = new ArrayList<>();
        private long now;
        private boolean visible;

        @Override
        public void showCursor() {
            visible = true;
        }

        @Override
        public void hideCursor() {
            visible = false;
        }

        @Override
        public void postHide(Runnable callback, long delayMs) {
            tasks.add(new ScheduledTask(now + delayMs, callback));
        }

        @Override
        public void cancelHide(Runnable callback) {
            for (int i = tasks.size() - 1; i >= 0; i--) {
                if (tasks.get(i).callback == callback) {
                    tasks.remove(i);
                }
            }
        }

        void postAt(long dueTime, Runnable callback) {
            tasks.add(new ScheduledTask(dueTime, callback));
        }

        int pendingCount() {
            return tasks.size();
        }

        Runnable onlyPending() {
            assertEquals("expected exactly one pending task", 1, tasks.size());
            return tasks.get(0).callback;
        }

        long onlyPendingDueTime() {
            assertEquals("expected exactly one pending task", 1, tasks.size());
            return tasks.get(0).dueTime;
        }

        void advanceTo(long targetTime) {
            while (true) {
                int nextIndex = -1;
                long nextDue = Long.MAX_VALUE;
                for (int i = 0; i < tasks.size(); i++) {
                    if (tasks.get(i).dueTime <= targetTime
                            && tasks.get(i).dueTime < nextDue) {
                        nextDue = tasks.get(i).dueTime;
                        nextIndex = i;
                    }
                }
                if (nextIndex < 0) {
                    break;
                }
                ScheduledTask next = tasks.remove(nextIndex);
                now = next.dueTime;
                next.callback.run();
            }
            now = targetTime;
        }

        @SuppressWarnings("unused")
        boolean isVisible() {
            return visible;
        }
    }

    private static final class ScheduledTask {
        final long dueTime;
        final Runnable callback;

        ScheduledTask(long dueTime, Runnable callback) {
            this.dueTime = dueTime;
            this.callback = callback;
        }
    }
}
