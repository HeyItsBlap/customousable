package io.github.virresh.matvt.engine.impl;

/**
 * Owns the cursor visibility policy and its single idle-hide callback.
 *
 * <p>The previous engine posted a fresh 30 s hide every time a movement key
 * repeated while also replacing its only reference to that callback. Those
 * orphaned callbacks could not be cancelled and, after a long held movement,
 * fired almost immediately after the key was released. This controller keeps
 * exactly one pending callback, cancels it on every activity and on every mode
 * change, and uses an identity check so a callback that has already been
 * replaced can never hide the cursor.</p>
 *
 * <p>Policy:</p>
 * <ul>
 *   <li>regular mouse mode: 30 s idle hide, restarted by the last
 *       movement/scroll/click activity and by returning from scroll mode;</li>
 *   <li>scroll mode: visible while scroll mode and mouse mode are active, with
 *       no idle-hide timer at all;</li>
 *   <li>mouse mode off or service teardown: hide and cancel everything.</li>
 * </ul>
 *
 * <p>This class has no Android imports and schedules through {@link Host}, so
 * the timer sequence can be tested deterministically on the host JVM.</p>
 */
public final class CursorVisibilityController {

    public static final long IDLE_HIDE_TIMEOUT_MS = 30_000L;

    public interface Host {
        void showCursor();

        void hideCursor();

        void postHide(Runnable callback, long delayMs);

        void cancelHide(Runnable callback);
    }

    private final Host host;

    private boolean mouseEnabled;
    private boolean scrollMode;
    private boolean visible;
    private Runnable pendingHide;

    public CursorVisibilityController(Host host) {
        this.host = host;
    }

    /** Show the cursor in regular mode. No idle timer starts until activity. */
    public void onMouseEnabled() {
        mouseEnabled = true;
        scrollMode = false;
        cancelPendingHide();
        show();
    }

    /** Mouse mode was turned off: hide immediately and drop all pending work. */
    public void onMouseDisabled() {
        mouseEnabled = false;
        scrollMode = false;
        cancelPendingHide();
        hide();
    }

    /**
     * Movement, scroll, click, or key-release activity. In regular mode this
     * starts a fresh 30 s idle countdown from that activity; in scroll mode it
     * only keeps the cursor visible.
     */
    public void onActivity() {
        if (!mouseEnabled) {
            return;
        }
        cancelPendingHide();
        show();
        if (!scrollMode) {
            scheduleHide();
        }
    }

    /**
     * Scroll-mode entry cancels any pending regular-mode hide. Leaving scroll
     * mode starts a fresh regular-mode countdown. Scroll mode is only active
     * while mouse mode is enabled.
     */
    public void onScrollModeChanged(boolean active) {
        boolean nextScrollMode = active && mouseEnabled;
        if (scrollMode == nextScrollMode) {
            return;
        }
        scrollMode = nextScrollMode;
        cancelPendingHide();
        if (!mouseEnabled) {
            hide();
            return;
        }
        show();
        if (!scrollMode) {
            scheduleHide();
        }
    }

    /** Accessibility service teardown: cancel the timer and hide the overlay. */
    public void shutdown() {
        mouseEnabled = false;
        scrollMode = false;
        cancelPendingHide();
        hide();
    }

    public boolean isMouseEnabled() {
        return mouseEnabled;
    }

    public boolean isScrollMode() {
        return scrollMode;
    }

    public boolean isVisible() {
        return visible;
    }

    private void scheduleHide() {
        cancelPendingHide();
        Runnable callback = new Runnable() {
            @Override
            public void run() {
                // A callback that was replaced/cancelled but still reaches the
                // scheduler must not hide the cursor.
                if (pendingHide != this) {
                    return;
                }
                pendingHide = null;
                if (mouseEnabled && !scrollMode) {
                    hide();
                }
            }
        };
        pendingHide = callback;
        host.postHide(callback, IDLE_HIDE_TIMEOUT_MS);
    }

    private void cancelPendingHide() {
        if (pendingHide != null) {
            host.cancelHide(pendingHide);
            pendingHide = null;
        }
    }

    private void show() {
        if (!visible) {
            visible = true;
            host.showCursor();
        }
    }

    private void hide() {
        if (visible) {
            visible = false;
            host.hideCursor();
        }
    }
}
