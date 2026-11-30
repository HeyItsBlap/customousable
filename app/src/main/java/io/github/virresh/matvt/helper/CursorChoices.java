package io.github.virresh.matvt.helper;

/**
 * The cursor carousel model: one ordered list of persisted choice names.
 *
 * <p>Entries 0..7 are the static cursors and keep their historical persisted
 * names and drawables. Entries 8..9 are the offline-converted animated packs;
 * they persist under the same {@code MOUSE_ICON} key and need no new
 * preference. Cycling wraps at the ends like the old spinner; focus movement
 * itself never wraps (that is owned by the layout's explicit focus chain).</p>
 */
public final class CursorChoices {

    public static final String DEFAULT = "Default";
    public static final String LIGHT = "Light";
    public static final String BMO = "BMO";
    public static final String CROSSHAIR = "Crosshair";
    public static final String PIKACHU = "Pikachu";
    public static final String GASTLY = "Gastly";
    public static final String IVYSAUR = "Ivysaur";
    public static final String GENGAR = "Gengar";
    public static final String KIRBY = "Kirby";
    public static final String STAR = "Star";

    /** Carousel order; also the only list the UI cycles through. */
    public static final String[] ORDER = {
            DEFAULT, LIGHT, BMO, CROSSHAIR, PIKACHU, GASTLY, IVYSAUR, GENGAR,
            KIRBY, STAR
    };

    private CursorChoices() {
    }

    /** Index of a persisted name, tolerating case; unknown names map to 0. */
    public static int indexOf(String name) {
        if (name != null) {
            for (int i = 0; i < ORDER.length; i++) {
                if (ORDER[i].equalsIgnoreCase(name)) {
                    return i;
                }
            }
        }
        return 0;
    }

    /** Choice at an index, clamped into range. */
    public static String at(int index) {
        if (index < 0) {
            return ORDER[0];
        }
        if (index >= ORDER.length) {
            return ORDER[ORDER.length - 1];
        }
        return ORDER[index];
    }

    /** Next choice, wrapping from the last back to the first. */
    public static String next(String current) {
        return ORDER[(indexOf(current) + 1) % ORDER.length];
    }

    /** Previous choice, wrapping from the first to the last. */
    public static String previous(String current) {
        return ORDER[(indexOf(current) + ORDER.length - 1) % ORDER.length];
    }

    /** Animated pack backing a choice, or null for static cursors. */
    public static String packForChoice(String name) {
        if (name == null) {
            return null;
        }
        if (KIRBY.equalsIgnoreCase(name)) {
            return "kirby";
        }
        if (STAR.equalsIgnoreCase(name)) {
            return "star";
        }
        return null;
    }
}
