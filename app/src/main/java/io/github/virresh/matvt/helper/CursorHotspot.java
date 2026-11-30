package io.github.virresh.matvt.helper;

/**
 * Per-cursor hotspot rules for the overlay renderer.
 *
 * <p>The logical pointer coordinate is also the coordinate used for clicks and
 * scroll gestures. Most cursors keep their top-left corner on that coordinate,
 * matching the shipped behavior. The crosshair artwork, however, is not
 * centered in its 32x32 tile (its bars span pixels 0..26 and intersect at
 * 13.5,13.5), so it must be drawn shifted left/up for its visual center to land
 * on the click point. The replacement scroll cursor is a symmetric vertical
 * resize icon and uses its tile center.</p>
 *
 * <p>This class is Android-free so the render math can be unit-tested on the
 * host JVM. It never changes the logical pointer; it only returns the draw
 * origin offset.</p>
 */
public final class CursorHotspot {

    public enum Anchor {
        /** Draw the bitmap with its top-left corner at the logical pointer. */
        TOP_LEFT,
        /** Draw the crosshair so its geometric center is at the pointer. */
        CROSSHAIR_CENTER,
        /** Draw the vertical-resize scroll icon centered on the pointer. */
        VERTICAL_RESIZE_CENTER
    }

    /**
     * Crosshair artwork center in the 32x32 source tile: the 9-pixel bars span
     * pixels 9..17, and the full artwork spans 0..26, so both centers are 13.5.
     */
    public static final float CROSSHAIR_CENTER_FRACTION = 13.5f / 32f;

    private CursorHotspot() {
    }

    /**
     * Offset in pixels from the logical pointer to the bitmap's top-left draw
     * origin, after bitmap scaling. Zero means the pointer is the top-left.
     */
    public static float offsetPx(Anchor anchor, int sizePx) {
        if (anchor == null || sizePx <= 0) {
            return 0f;
        }
        switch (anchor) {
            case CROSSHAIR_CENTER:
                return sizePx * CROSSHAIR_CENTER_FRACTION;
            case VERTICAL_RESIZE_CENTER:
                return sizePx * 0.5f;
            case TOP_LEFT:
            default:
                return 0f;
        }
    }

    /** Draw origin for one axis; the logical pointer itself is unchanged. */
    public static float renderOrigin(float pointerCoordinate, float offsetPx) {
        return pointerCoordinate - offsetPx;
    }
}
