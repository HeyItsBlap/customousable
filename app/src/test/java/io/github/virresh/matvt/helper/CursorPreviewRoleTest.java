package io.github.virresh.matvt.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * View-only preview-role contract: label/mapping text, the center-key repeat
 * guard, and the TalkBack announcement. No preference or engine behaviour is
 * involved here by construction (this class has no Android imports).
 */
public class CursorPreviewRoleTest {

    @Test
    public void roleLabelsAreNormalAndScroll() {
        assertEquals("Normal", CursorPreviewRole.roleLabel(false));
        assertEquals("Scroll", CursorPreviewRole.roleLabel(true));
        assertEquals("Normal", CursorPreviewRole.LABEL_NORMAL);
        assertEquals("Scroll", CursorPreviewRole.LABEL_SCROLL);
    }

    @Test
    public void staticChoicesUseTheGenericScrollAsset() {
        String[] statics = {"Default", "Light", "BMO", "Crosshair",
                "Pikachu", "Gastly", "Ivysaur", "Gengar"};
        assertEquals(8, statics.length);
        for (String choice : statics) {
            assertFalse("animated: " + choice,
                    CursorPreviewRole.isAnimatedChoice(choice));
            assertTrue("generic scroll: " + choice,
                    CursorPreviewRole.usesGenericScrollAsset(choice));
        }
    }

    @Test
    public void animatedChoicesUseTheirOwnScrollTimelines() {
        assertTrue(CursorPreviewRole.isAnimatedChoice("Kirby"));
        assertTrue(CursorPreviewRole.isAnimatedChoice("Star"));
        assertFalse(CursorPreviewRole.usesGenericScrollAsset("Kirby"));
        assertFalse(CursorPreviewRole.usesGenericScrollAsset("Star"));
        assertFalse(CursorPreviewRole.isAnimatedChoice(null));
        assertTrue(CursorPreviewRole.usesGenericScrollAsset(null));
    }

    @Test
    public void onlyTheFirstKeyDownToggles() {
        // ACTION_DOWN is 0, ACTION_UP is 1; anything else never toggles.
        assertTrue(CursorPreviewRole.shouldTogglePreview(0, 0));
        assertFalse("held center must not re-toggle",
                CursorPreviewRole.shouldTogglePreview(0, 1));
        assertFalse("held center must not re-toggle",
                CursorPreviewRole.shouldTogglePreview(0, 5));
        assertFalse("key-up must not toggle",
                CursorPreviewRole.shouldTogglePreview(1, 0));
        assertFalse(CursorPreviewRole.shouldTogglePreview(2, 0));
    }

    @Test
    public void announcementNamesIconRoleAndActions() {
        String normal = CursorPreviewRole.announcement("Gengar", false);
        assertTrue(normal.contains("Gengar"));
        assertTrue(normal.contains("Normal"));
        assertTrue(normal.contains("Scroll"));
        String scroll = CursorPreviewRole.announcement("Kirby", true);
        assertTrue(scroll.contains("Kirby"));
        assertTrue(scroll.contains("Scroll"));
        assertTrue(scroll.contains("Normal"));
    }
}
