package io.github.virresh.matvt.helper;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Host-JVM tests for the shipped phone release's cursor-size rules and the
 * catfork.2 -> catfork.3 preference mapping. No Android APIs are involved.
 */
public class CursorSizingTest {

    @Test
    public void phoneReleaseUsesTwentyOneTenPixelSteps() {
        assertEquals(20, CursorSizing.PHONE_MAX_MOUSE_SIZE_STEP);
        assertEquals(1, CursorSizing.PHONE_DEFAULT_MOUSE_SIZE_STEP);
        assertEquals(10, CursorSizing.PHONE_MOUSE_SIZE_STEP_PX);

        assertEquals(10, CursorSizing.cursorSizePx(0));
        assertEquals(20, CursorSizing.cursorSizePx(1));
        assertEquals(50, CursorSizing.cursorSizePx(4));
        assertEquals(210, CursorSizing.cursorSizePx(20));
    }

    @Test
    public void outOfRangeStepsClampToThePhoneRange() {
        assertEquals(10, CursorSizing.cursorSizePx(-100));
        assertEquals(10, CursorSizing.cursorSizePx(-1));
        assertEquals(210, CursorSizing.cursorSizePx(21));
        assertEquals(210, CursorSizing.cursorSizePx(999));
        assertEquals(0, CursorSizing.clampMouseSizeStep(-1));
        assertEquals(20, CursorSizing.clampMouseSizeStep(21));
    }

    @Test
    public void legacyPositionsKeepTheirDrawnSize() {
        // catfork.2 0..3 were 50/100/150/200 px at a 50 px base.
        int[] legacy = {0, 1, 2, 3};
        int[] expectedSteps = {4, 9, 14, 19};
        for (int i = 0; i < legacy.length; i++) {
            int mapped = CursorSizing.migrateLegacyMouseSizeStep(legacy[i]);
            assertEquals(expectedSteps[i], mapped);
            assertEquals(50 * (legacy[i] + 1), CursorSizing.cursorSizePx(mapped));
        }
    }

    @Test
    public void legacyMaximumClampsToPhoneMaximum() {
        // 250 px cannot be represented on the 10..210 px phone grid.
        assertEquals(20, CursorSizing.migrateLegacyMouseSizeStep(4));
        assertEquals(210, CursorSizing.cursorSizePx(
                CursorSizing.migrateLegacyMouseSizeStep(4)));
    }

    @Test
    public void phoneGridValuesAreNotRemapped() {
        for (int step = 5; step <= 20; step++) {
            assertEquals(step, CursorSizing.migrateLegacyMouseSizeStep(step));
        }
        assertEquals(20, CursorSizing.migrateLegacyMouseSizeStep(21));
        assertEquals(0, CursorSizing.migrateLegacyMouseSizeStep(-1));
    }
}
