package io.github.virresh.matvt.helper;

/**
 * Phone-release cursor sizing rules.
 *
 * <p>The shipped v1.0.3 phone APK uses a 21-position mouse-size slider
 * ({@code 0..20}) and draws the cursor at {@code (step + 1) * 10} pixels. These
 * rules are kept free of Android APIs so they can be tested on the host JVM.
 * The shipped phone's landscape layout still used the TV four-step slider; this
 * fork uses the phone-grid range in both orientations for a consistent
 * selection.</p>
 */
public final class CursorSizing {

    /** Highest mouse-size seekbar position in the shipped phone release. */
    public static final int PHONE_MAX_MOUSE_SIZE_STEP = 20;

    /** Default mouse-size seekbar position in the shipped phone release. */
    public static final int PHONE_DEFAULT_MOUSE_SIZE_STEP = 1;

    /** Pixels added per mouse-size step in the shipped phone release. */
    public static final int PHONE_MOUSE_SIZE_STEP_PX = 10;

    /** Highest position used by the catfork.2 / upstream four-step slider. */
    public static final int LEGACY_MAX_MOUSE_SIZE_STEP = 4;

    /** Highest scroll-speed seekbar position in the shipped phone release. */
    public static final int PHONE_MAX_SCROLL_SPEED = 20;

    /** Default scroll-speed seekbar position in the shipped phone release. */
    public static final int PHONE_DEFAULT_SCROLL_SPEED = 4;

    private CursorSizing() {
    }

    /** Clamp any stored or UI value onto the phone's 0..20 grid. */
    public static int clampMouseSizeStep(int step) {
        return Math.max(0, Math.min(PHONE_MAX_MOUSE_SIZE_STEP, step));
    }

    /** Cursor edge length in pixels for a phone-grid step (10..210 px). */
    public static int cursorSizePx(int step) {
        return (clampMouseSizeStep(step) + 1) * PHONE_MOUSE_SIZE_STEP_PX;
    }

    /**
     * Maps the five positions of the previous 50-px-per-step slider onto the
     * phone's 10-px grid without shrinking an existing selection.
     *
     * <p>Legacy 0/1/2/3 become 4/9/14/19 and keep exactly 50/100/150/200 px.
     * Legacy 4 was 250 px, above the phone's 210 px maximum, so it becomes 20.
     * Values above the old maximum are assumed to be on the phone grid already
     * and are only clamped.</p>
     */
    public static int migrateLegacyMouseSizeStep(int stored) {
        if (stored < 0) {
            return 0;
        }
        if (stored > LEGACY_MAX_MOUSE_SIZE_STEP) {
            return clampMouseSizeStep(stored);
        }
        int phoneStep = (stored + 1) * 5 - 1;
        return Math.min(PHONE_MAX_MOUSE_SIZE_STEP, phoneStep);
    }
}
