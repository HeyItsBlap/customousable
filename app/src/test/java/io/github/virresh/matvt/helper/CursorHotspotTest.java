package io.github.virresh.matvt.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Render-hotspot tests: the logical pointer stays the click/scroll coordinate,
 * while only the bitmap draw origin moves for the crosshair and scroll icons.
 */
public class CursorHotspotTest {

    private static final float EPSILON = 0.0001f;

    @Test
    public void ordinaryCursorsKeepTheHistoricalTopLeftOrigin() {
        for (int size : new int[]{10, 20, 50, 210}) {
            assertEquals(0f, CursorHotspot.offsetPx(CursorHotspot.Anchor.TOP_LEFT, size), EPSILON);
            assertEquals(100f,
                    CursorHotspot.renderOrigin(100f,
                            CursorHotspot.offsetPx(CursorHotspot.Anchor.TOP_LEFT, size)),
                    EPSILON);
        }
    }

    @Test
    public void crosshairArtworkCenterTracksCursorScaling() {
        // The crosshair bars intersect at 13.5/32 of the source tile.
        assertEquals(4.21875f,
                CursorHotspot.offsetPx(CursorHotspot.Anchor.CROSSHAIR_CENTER, 10), EPSILON);
        assertEquals(8.4375f,
                CursorHotspot.offsetPx(CursorHotspot.Anchor.CROSSHAIR_CENTER, 20), EPSILON);
        assertEquals(210f * 13.5f / 32f,
                CursorHotspot.offsetPx(CursorHotspot.Anchor.CROSSHAIR_CENTER, 210), EPSILON);
    }

    @Test
    public void crosshairVisualCenterLandsOnTheClickPoint() {
        float pointerX = 640f;
        float pointerY = 360f;
        int size = 20;
        float offset = CursorHotspot.offsetPx(CursorHotspot.Anchor.CROSSHAIR_CENTER, size);

        float drawX = CursorHotspot.renderOrigin(pointerX, offset);
        float drawY = CursorHotspot.renderOrigin(pointerY, offset);

        // draw origin + scaled artwork center == logical click coordinate.
        assertEquals(pointerX, drawX + size * CursorHotspot.CROSSHAIR_CENTER_FRACTION, EPSILON);
        assertEquals(pointerY, drawY + size * CursorHotspot.CROSSHAIR_CENTER_FRACTION, EPSILON);
    }

    @Test
    public void scrollIconUsesItsOwnCenterAndDoesNotInheritCrosshairOffset() {
        int size = 20;
        float scrollOffset = CursorHotspot.offsetPx(
                CursorHotspot.Anchor.VERTICAL_RESIZE_CENTER, size);
        float crosshairOffset = CursorHotspot.offsetPx(
                CursorHotspot.Anchor.CROSSHAIR_CENTER, size);

        assertEquals(10f, scrollOffset, EPSILON);
        assertTrue("scroll and crosshair must be distinct render anchors",
                Math.abs(scrollOffset - crosshairOffset) > 0.1f);
    }

    @Test
    public void iconSwitchChangesOnlyTheDrawOriginNotThePointer() {
        float pointer = 100f;
        float ordinary = CursorHotspot.renderOrigin(pointer,
                CursorHotspot.offsetPx(CursorHotspot.Anchor.TOP_LEFT, 20));
        float crosshair = CursorHotspot.renderOrigin(pointer,
                CursorHotspot.offsetPx(CursorHotspot.Anchor.CROSSHAIR_CENTER, 20));
        float scroll = CursorHotspot.renderOrigin(pointer,
                CursorHotspot.offsetPx(CursorHotspot.Anchor.VERTICAL_RESIZE_CENTER, 20));

        // The logical pointer is an input to every call and is never mutated.
        assertEquals(100f, pointer, EPSILON);
        assertEquals(100f, ordinary, EPSILON);
        assertEquals(100f - 8.4375f, crosshair, EPSILON);
        assertEquals(90f, scroll, EPSILON);
    }

    @Test
    public void edgePointerUsesSameOffsetWithoutMovingTheLogicalPointer() {
        float offset = CursorHotspot.offsetPx(CursorHotspot.Anchor.CROSSHAIR_CENTER, 20);

        // The pointer stays at screen coordinate 0; only the bitmap draw origin
        // becomes negative and the outer half of the cursor can clip.
        assertEquals(-offset, CursorHotspot.renderOrigin(0f, offset), EPSILON);
    }
}
