package io.github.virresh.matvt.helper;

/**
 * Small cross-component flag used while the settings screen is listening for a
 * hardware key. The accessibility service normally consumes the configured
 * boss key and D-Pad/color keys before the foreground activity sees them; while
 * this flag is set, the service passes keys through so GuiActivity can observe
 * the real hardware event and populate both key code and scan code.
 *
 * <p>This is process-local state only. GuiActivity clears it on capture
 * completion, cancellation, or pause.</p>
 */
public final class KeyCaptureState {

    private static volatile boolean armed;

    private KeyCaptureState() {
    }

    public static void setCaptureArmed(boolean value) {
        armed = value;
    }

    public static boolean isCaptureArmed() {
        return armed;
    }
}
