package io.github.virresh.matvt.engine.impl;

/**
 * Decides whether a hardware key event is the configured activation key.
 *
 * <p>The original MATVT configuration stored an Android key code. The default
 * mode remains {@link #MODE_KEYCODE} so an existing installation keeps exactly
 * the same activation behaviour. In {@link #MODE_SCANCODE} mode the value is
 * compared with {@code KeyEvent.getScanCode()} instead.</p>
 *
 * <p>This class deliberately contains no Android imports so that the matching
 * rules can be covered by plain JVM unit tests. Code 0 is never treated as a
 * match: it is the Android "unknown key" value and also the "scan code not
 * available" value.</p>
 */
public final class KeyEventMatcher {

    public static final String MODE_KEYCODE = "keycode";
    public static final String MODE_SCANCODE = "scancode";

    private KeyEventMatcher() {
    }

    /**
     * Returns a known mode for any persisted value. Unknown or corrupt values
     * fall back to key code matching, which is the pre-fork default.
     */
    public static String normalizeMode(String mode) {
        if (mode != null) {
            String trimmed = mode.trim();
            if (MODE_SCANCODE.equalsIgnoreCase(trimmed) || "scan".equalsIgnoreCase(trimmed)) {
                return MODE_SCANCODE;
            }
        }
        return MODE_KEYCODE;
    }

    public static boolean isScanCodeMode(String mode) {
        return MODE_SCANCODE.equals(normalizeMode(mode));
    }

    /**
     * @param mode           persisted mode, see {@link #normalizeMode(String)}
     * @param configuredCode value saved in the override preference
     * @param keyCode        {@code KeyEvent.getKeyCode()} of the incoming event
     * @param scanCode       {@code KeyEvent.getScanCode()} of the incoming event
     * @return true only when the selected field matches and both values are non-zero
     */
    public static boolean matches(String mode, int configuredCode, int keyCode, int scanCode) {
        if (configuredCode <= 0) {
            return false;
        }
        if (isScanCodeMode(mode)) {
            return scanCode > 0 && scanCode == configuredCode;
        }
        return keyCode > 0 && keyCode == configuredCode;
    }
}
