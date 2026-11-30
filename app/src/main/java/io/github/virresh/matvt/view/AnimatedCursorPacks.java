package io.github.virresh.matvt.view;

import io.github.virresh.matvt.R;
import io.github.virresh.matvt.helper.AnimatedCursorTimeline;
import io.github.virresh.matvt.helper.CursorChoices;

/**
 * Internal registry hook for the offline-converted animated cursors.
 *
 * <p>Generated from the user-supplied .ani files (see conversion_manifest.json
 * next to the originals and docs/PHONE-FORK.md). There is deliberately NO
 * settings UI for this yet: the active pack/role mapping below is the only
 * switch until the animation picker design is approved.</p>
 */
public final class AnimatedCursorPacks {

    /** Master switch for the animated backend. Static icons are untouched. */
    static final boolean ENABLED = true;

    /** Pack backing a persisted cursor choice, or null for static cursors. */
    public static String packForChoice(String choice) {
        if (!ENABLED) {
            return null;
        }
        return CursorChoices.packForChoice(choice);
    }

    public static final class Role {
        public final int[] frames;
        public final AnimatedCursorTimeline timeline;
        public final float hotspotX;
        public final float hotspotY;
        public final boolean smoothScale;

        Role(int[] frames, long[] stepMs, int[] stepFrames,
                float hotspotX, float hotspotY, boolean smoothScale) {
            this.frames = frames;
            this.timeline = new AnimatedCursorTimeline(stepFrames, stepMs);
            this.hotspotX = hotspotX;
            this.hotspotY = hotspotY;
            this.smoothScale = smoothScale;
        }
    }
    private static final int[] KIRBY_NORMAL_FRAMES = {
            R.drawable.anim_kirby_n_f00,
            R.drawable.anim_kirby_n_f01,
            R.drawable.anim_kirby_n_f02,
            R.drawable.anim_kirby_n_f03
    };
    private static final long[] KIRBY_NORMAL_STEP_MS = {117L, 167L, 117L, 117L, 167L, 117L};
    private static final int[] KIRBY_NORMAL_STEP_FRAMES = {0, 1, 0, 2, 3, 2};
    // Hotspot 0.00000,0.00000 from the .ani icon headers; 4 unique frames, 6 steps, 802ms cycle.
    static final Role KIRBY_NORMAL = new Role(KIRBY_NORMAL_FRAMES, KIRBY_NORMAL_STEP_MS, KIRBY_NORMAL_STEP_FRAMES, 0.0f, 0.0f, false);

    private static final int[] KIRBY_SCROLL_FRAMES = {
            R.drawable.anim_kirby_s_f00,
            R.drawable.anim_kirby_s_f01,
            R.drawable.anim_kirby_s_f02,
            R.drawable.anim_kirby_s_f03,
            R.drawable.anim_kirby_s_f04,
            R.drawable.anim_kirby_s_f05,
            R.drawable.anim_kirby_s_f06,
            R.drawable.anim_kirby_s_f07,
            R.drawable.anim_kirby_s_f08,
            R.drawable.anim_kirby_s_f09,
            R.drawable.anim_kirby_s_f10,
            R.drawable.anim_kirby_s_f11,
            R.drawable.anim_kirby_s_f12,
            R.drawable.anim_kirby_s_f13,
            R.drawable.anim_kirby_s_f14,
            R.drawable.anim_kirby_s_f15,
            R.drawable.anim_kirby_s_f16,
            R.drawable.anim_kirby_s_f17,
            R.drawable.anim_kirby_s_f18,
            R.drawable.anim_kirby_s_f19,
            R.drawable.anim_kirby_s_f20,
            R.drawable.anim_kirby_s_f21,
            R.drawable.anim_kirby_s_f22,
            R.drawable.anim_kirby_s_f23
    };
    private static final long[] KIRBY_SCROLL_STEP_MS = {200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L, 200L};
    private static final int[] KIRBY_SCROLL_STEP_FRAMES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23};
    // Hotspot 0.50000,0.50000 from the .ani icon headers; 24 unique frames, 24 steps, 4800ms cycle.
    static final Role KIRBY_SCROLL = new Role(KIRBY_SCROLL_FRAMES, KIRBY_SCROLL_STEP_MS, KIRBY_SCROLL_STEP_FRAMES, 0.5f, 0.5f, true);

    private static final int[] STAR_NORMAL_FRAMES = {
            R.drawable.anim_star_n_f000,
            R.drawable.anim_star_n_f001,
            R.drawable.anim_star_n_f002,
            R.drawable.anim_star_n_f003,
            R.drawable.anim_star_n_f004,
            R.drawable.anim_star_n_f005,
            R.drawable.anim_star_n_f006,
            R.drawable.anim_star_n_f007,
            R.drawable.anim_star_n_f008,
            R.drawable.anim_star_n_f009,
            R.drawable.anim_star_n_f010,
            R.drawable.anim_star_n_f011,
            R.drawable.anim_star_n_f012,
            R.drawable.anim_star_n_f013,
            R.drawable.anim_star_n_f014,
            R.drawable.anim_star_n_f015,
            R.drawable.anim_star_n_f016,
            R.drawable.anim_star_n_f017,
            R.drawable.anim_star_n_f018,
            R.drawable.anim_star_n_f019,
            R.drawable.anim_star_n_f020,
            R.drawable.anim_star_n_f021,
            R.drawable.anim_star_n_f022,
            R.drawable.anim_star_n_f023,
            R.drawable.anim_star_n_f024,
            R.drawable.anim_star_n_f025,
            R.drawable.anim_star_n_f026,
            R.drawable.anim_star_n_f027,
            R.drawable.anim_star_n_f028,
            R.drawable.anim_star_n_f029,
            R.drawable.anim_star_n_f030,
            R.drawable.anim_star_n_f031,
            R.drawable.anim_star_n_f032,
            R.drawable.anim_star_n_f033,
            R.drawable.anim_star_n_f034,
            R.drawable.anim_star_n_f035,
            R.drawable.anim_star_n_f036,
            R.drawable.anim_star_n_f037,
            R.drawable.anim_star_n_f038,
            R.drawable.anim_star_n_f039,
            R.drawable.anim_star_n_f040,
            R.drawable.anim_star_n_f041,
            R.drawable.anim_star_n_f042,
            R.drawable.anim_star_n_f043,
            R.drawable.anim_star_n_f044,
            R.drawable.anim_star_n_f045,
            R.drawable.anim_star_n_f046,
            R.drawable.anim_star_n_f047,
            R.drawable.anim_star_n_f048,
            R.drawable.anim_star_n_f049,
            R.drawable.anim_star_n_f050,
            R.drawable.anim_star_n_f051,
            R.drawable.anim_star_n_f052,
            R.drawable.anim_star_n_f053,
            R.drawable.anim_star_n_f054,
            R.drawable.anim_star_n_f055,
            R.drawable.anim_star_n_f056,
            R.drawable.anim_star_n_f057,
            R.drawable.anim_star_n_f058,
            R.drawable.anim_star_n_f059,
            R.drawable.anim_star_n_f060,
            R.drawable.anim_star_n_f061,
            R.drawable.anim_star_n_f062,
            R.drawable.anim_star_n_f063,
            R.drawable.anim_star_n_f064,
            R.drawable.anim_star_n_f065,
            R.drawable.anim_star_n_f066,
            R.drawable.anim_star_n_f067,
            R.drawable.anim_star_n_f068,
            R.drawable.anim_star_n_f069,
            R.drawable.anim_star_n_f070,
            R.drawable.anim_star_n_f071,
            R.drawable.anim_star_n_f072,
            R.drawable.anim_star_n_f073,
            R.drawable.anim_star_n_f074,
            R.drawable.anim_star_n_f075,
            R.drawable.anim_star_n_f076,
            R.drawable.anim_star_n_f077,
            R.drawable.anim_star_n_f078,
            R.drawable.anim_star_n_f079,
            R.drawable.anim_star_n_f080,
            R.drawable.anim_star_n_f081,
            R.drawable.anim_star_n_f082,
            R.drawable.anim_star_n_f083,
            R.drawable.anim_star_n_f084,
            R.drawable.anim_star_n_f085,
            R.drawable.anim_star_n_f086,
            R.drawable.anim_star_n_f087,
            R.drawable.anim_star_n_f088,
            R.drawable.anim_star_n_f089,
            R.drawable.anim_star_n_f090,
            R.drawable.anim_star_n_f091,
            R.drawable.anim_star_n_f092,
            R.drawable.anim_star_n_f093,
            R.drawable.anim_star_n_f094,
            R.drawable.anim_star_n_f095,
            R.drawable.anim_star_n_f096,
            R.drawable.anim_star_n_f097,
            R.drawable.anim_star_n_f098,
            R.drawable.anim_star_n_f099
    };
    private static final long[] STAR_NORMAL_STEP_MS = {134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L, 134L};
    private static final int[] STAR_NORMAL_STEP_FRAMES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79, 80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 94, 95, 96, 97, 98, 99};
    // Hotspot 0.09375,0.06250 from the .ani icon headers; 100 unique frames, 100 steps, 13400ms cycle.
    static final Role STAR_NORMAL = new Role(STAR_NORMAL_FRAMES, STAR_NORMAL_STEP_MS, STAR_NORMAL_STEP_FRAMES, 0.09375f, 0.0625f, true);

    private static final int[] STAR_SCROLL_FRAMES = {
            R.drawable.anim_star_s_f00,
            R.drawable.anim_star_s_f01,
            R.drawable.anim_star_s_f02,
            R.drawable.anim_star_s_f03,
            R.drawable.anim_star_s_f04,
            R.drawable.anim_star_s_f05,
            R.drawable.anim_star_s_f06,
            R.drawable.anim_star_s_f07,
            R.drawable.anim_star_s_f08,
            R.drawable.anim_star_s_f09,
            R.drawable.anim_star_s_f10,
            R.drawable.anim_star_s_f11,
            R.drawable.anim_star_s_f12
    };
    private static final long[] STAR_SCROLL_STEP_MS = {132L, 132L, 132L, 132L, 132L, 132L, 132L, 132L, 132L, 132L, 132L, 132L, 100L};
    private static final int[] STAR_SCROLL_STEP_FRAMES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
    // Hotspot 0.46875,0.46875 from the .ani icon headers; 13 unique frames, 13 steps, 1684ms cycle.
    static final Role STAR_SCROLL = new Role(STAR_SCROLL_FRAMES, STAR_SCROLL_STEP_MS, STAR_SCROLL_STEP_FRAMES, 0.46875f, 0.46875f, true);

    /** Role animation for one cursor mode, or null when disabled/unknown. */
    public static Role forMode(boolean scrollMode) {
        return forPackRole("kirby", scrollMode);
    }

    /** Role animation for an explicit pack, or null when disabled/unknown. */
    public static Role forPackRole(String pack, boolean scrollMode) {
        if (!ENABLED) {
            return null;
        }
        if ("kirby".equals(pack)) {
            return scrollMode ? KIRBY_SCROLL : KIRBY_NORMAL;
        }
        if ("star".equals(pack)) {
            return scrollMode ? STAR_SCROLL : STAR_NORMAL;
        }
        return null;
    }

    private AnimatedCursorPacks() {
    }
}
