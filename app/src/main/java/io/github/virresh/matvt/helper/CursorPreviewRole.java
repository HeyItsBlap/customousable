package io.github.virresh.matvt.helper;

/**
 * View-only preview-role rules for the cursor carousel.
 *
 * <p>The settings screen shows each persisted cursor choice in either its
 * {@code Normal} or its {@code Scroll} variant. The role is display-only: it
 * never changes the persisted {@code MOUSE_ICON} preference, the
 * {@link io.github.virresh.matvt.engine.impl.MouseEmulationEngine} scroll
 * state, the overlay cursor, or activation. Static choices preview the shared
 * generic vertical-scroll asset; animated packs (Kirby/Star) preview their own
 * matching scroll timelines.</p>
 *
 * <p>Android-free so the mapping, repeat guard and announcement text can be
 * unit-tested on the host JVM.</p>
 */
public final class CursorPreviewRole {

    /** Label shown under the cursor name for the live (normal) variant. */
    public static final String LABEL_NORMAL = "Normal";
    /** Label shown under the cursor name for the scroll-variant preview. */
    public static final String LABEL_SCROLL = "Scroll";

    private CursorPreviewRole() {
    }

    /** True for Kirby/Star, whose scroll preview is their own scroll timeline. */
    public static boolean isAnimatedChoice(String choice) {
        return CursorChoices.packForChoice(choice) != null;
    }

    /** True for the eight static choices: scroll preview is the generic asset. */
    public static boolean usesGenericScrollAsset(String choice) {
        return !isAnimatedChoice(choice);
    }

    /** Role label for the current preview state. */
    public static String roleLabel(boolean scrollPreview) {
        return scrollPreview ? LABEL_SCROLL : LABEL_NORMAL;
    }

    /**
     * Center-key toggle decision for a key event described by its action and
     * repeat count ({@code KeyEvent.ACTION_DOWN} is 0, {@code ACTION_UP} is 1).
     * Only the first key-down toggles; repeats and key-ups are consumed
     * without toggling so a held center key (or the framework click that
     * follows it) can never double-toggle.
     */
    public static boolean shouldTogglePreview(int action, int repeatCount) {
        return action == 0 && repeatCount == 0;
    }

    /** TalkBack announcement for the current icon plus its preview role. */
    public static String announcement(String choice, boolean scrollPreview) {
        return "Cursor " + choice + ", " + roleLabel(scrollPreview) + " preview."
                + " Left or right to change cursor,"
                + " center to preview "
                + (scrollPreview ? LABEL_NORMAL : LABEL_SCROLL)
                + ", up or down to leave.";
    }
}
