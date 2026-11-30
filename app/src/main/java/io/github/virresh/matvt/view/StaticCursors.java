package io.github.virresh.matvt.view;

import java.util.LinkedHashMap;
import java.util.Map;

import io.github.virresh.matvt.R;
import io.github.virresh.matvt.helper.CursorChoices;

/**
 * Static cursor drawables by persisted choice name.
 *
 * <p>Replaces the old spinner adapter's lookup table. Animated choices
 * (Kirby/Star) have no static drawable and resolve through
 * {@link AnimatedCursorPacks} instead; this table covers the eight static
 * cursors only. Insertion order is the carousel order.</p>
 */
public final class StaticCursors {

    private static final Map<String, Integer> RES = new LinkedHashMap<>();

    static {
        // Keep the two upstream names unchanged so existing persisted
        // preferences survive.
        RES.put(CursorChoices.DEFAULT, R.drawable.pointer);
        RES.put(CursorChoices.LIGHT, R.drawable.pointer_light);
        RES.put(CursorChoices.BMO, R.drawable.cursor_bmo);
        RES.put(CursorChoices.CROSSHAIR, R.drawable.cursor_crosshair);
        RES.put(CursorChoices.PIKACHU, R.drawable.cursor_pikachu);
        RES.put(CursorChoices.GASTLY, R.drawable.cursor_gastly);
        RES.put(CursorChoices.IVYSAUR, R.drawable.cursor_ivysaur);
        RES.put(CursorChoices.GENGAR, R.drawable.cursor_gengar);
    }

    private StaticCursors() {
    }

    /** Drawable for a static choice, or {@code fallback} for animated/unknown. */
    public static int resFor(String choice, int fallback) {
        Integer res = RES.get(choice);
        if (res != null) {
            return res;
        }
        if (choice != null) {
            for (Map.Entry<String, Integer> entry : RES.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(choice)) {
                    return entry.getValue();
                }
            }
        }
        return fallback;
    }

    /** The two large smooth pointers scale filtered; pixel-art stays crisp. */
    public static boolean isSmooth(String choice) {
        return CursorChoices.DEFAULT.equalsIgnoreCase(choice)
                || CursorChoices.LIGHT.equalsIgnoreCase(choice);
    }
}
