package io.github.virresh.matvt.engine.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Deterministic tests for the activation-key matching rules. These run on the
 * host JVM and do not need a device.
 */
public class KeyEventMatcherTest {

    private static final int KEYCODE_MUTE = 164;
    private static final int SCANCODE_MUTE = 113;

    @Test
    public void keyCodeIsTheLegacyDefaultMode() {
        assertEquals(KeyEventMatcher.MODE_KEYCODE, KeyEventMatcher.normalizeMode(null));
        assertEquals(KeyEventMatcher.MODE_KEYCODE, KeyEventMatcher.normalizeMode(""));
        assertEquals(KeyEventMatcher.MODE_KEYCODE, KeyEventMatcher.normalizeMode("unknown"));
        assertEquals(KeyEventMatcher.MODE_KEYCODE, KeyEventMatcher.normalizeMode(KeyEventMatcher.MODE_KEYCODE));
    }

    @Test
    public void scanCodeModeAcceptsOnlyTheScanCode() {
        assertEquals(KeyEventMatcher.MODE_SCANCODE, KeyEventMatcher.normalizeMode("scan"));
        assertEquals(KeyEventMatcher.MODE_SCANCODE, KeyEventMatcher.normalizeMode(" SCANCODE "));
        assertTrue(KeyEventMatcher.matches(KeyEventMatcher.MODE_SCANCODE,
                SCANCODE_MUTE, KEYCODE_MUTE, SCANCODE_MUTE));
        assertFalse("A key code must not satisfy scan-code mode",
                KeyEventMatcher.matches(KeyEventMatcher.MODE_SCANCODE,
                        KEYCODE_MUTE, KEYCODE_MUTE, SCANCODE_MUTE));
        assertFalse("Scan-code mode must not fall back to key code",
                KeyEventMatcher.matches(KeyEventMatcher.MODE_SCANCODE,
                        KEYCODE_MUTE, SCANCODE_MUTE, 0));
    }

    @Test
    public void keyCodeModeAcceptsOnlyTheKeyCode() {
        assertTrue(KeyEventMatcher.matches(KeyEventMatcher.MODE_KEYCODE,
                KEYCODE_MUTE, KEYCODE_MUTE, SCANCODE_MUTE));
        assertFalse("A scan code must not satisfy key-code mode",
                KeyEventMatcher.matches(KeyEventMatcher.MODE_KEYCODE,
                        SCANCODE_MUTE, KEYCODE_MUTE, SCANCODE_MUTE));
        assertFalse(KeyEventMatcher.matches(KeyEventMatcher.MODE_KEYCODE,
                KEYCODE_MUTE, 0, KEYCODE_MUTE));
    }

    @Test
    public void zeroAndNegativeValuesNeverMatch() {
        assertFalse(KeyEventMatcher.matches(KeyEventMatcher.MODE_KEYCODE, 0, KEYCODE_MUTE, SCANCODE_MUTE));
        assertFalse(KeyEventMatcher.matches(KeyEventMatcher.MODE_SCANCODE, 0, KEYCODE_MUTE, SCANCODE_MUTE));
        // In key-code mode the scan code is irrelevant, including when absent.
        assertTrue(KeyEventMatcher.matches(KeyEventMatcher.MODE_KEYCODE, KEYCODE_MUTE, KEYCODE_MUTE, 0));
        assertFalse(KeyEventMatcher.matches(KeyEventMatcher.MODE_SCANCODE, SCANCODE_MUTE, KEYCODE_MUTE, 0));
        assertFalse(KeyEventMatcher.matches(KeyEventMatcher.MODE_KEYCODE, -1, -1, -1));
    }

    @Test
    public void corruptModeFallsBackToKeyCodeMatching() {
        assertTrue(KeyEventMatcher.matches("garbage", KEYCODE_MUTE, KEYCODE_MUTE, SCANCODE_MUTE));
        assertFalse(KeyEventMatcher.matches("garbage", SCANCODE_MUTE, KEYCODE_MUTE, SCANCODE_MUTE));
    }
}
