package io.github.virresh.matvt.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CursorChoicesTest {

    @Test
    public void orderHoldsEightStaticPlusTwoAnimated() {
        assertEquals(10, CursorChoices.ORDER.length);
        assertEquals("Default", CursorChoices.ORDER[0]);
        assertEquals("Gengar", CursorChoices.ORDER[7]);
        assertEquals("Kirby", CursorChoices.ORDER[8]);
        assertEquals("Star", CursorChoices.ORDER[9]);
    }

    @Test
    public void persistedNamesResolveTolerantly() {
        assertEquals(0, CursorChoices.indexOf("Default"));
        assertEquals(0, CursorChoices.indexOf("default"));
        assertEquals(8, CursorChoices.indexOf("kirby"));
        assertEquals(0, CursorChoices.indexOf("nope"));
        assertEquals(0, CursorChoices.indexOf(null));
    }

    @Test
    public void cyclingWrapsLikeASpinner() {
        assertEquals("Light", CursorChoices.next("Default"));
        assertEquals("Star", CursorChoices.previous("Default"));
        assertEquals("Default", CursorChoices.next("Star"));
        assertEquals("Gengar", CursorChoices.previous("Kirby"));
    }

    @Test
    public void packsMapOnlyForAnimatedChoices() {
        assertEquals("kirby", CursorChoices.packForChoice("Kirby"));
        assertEquals("star", CursorChoices.packForChoice("Star"));
        assertEquals(null, CursorChoices.packForChoice("Default"));
        assertEquals(null, CursorChoices.packForChoice("Gengar"));
        assertEquals(null, CursorChoices.packForChoice(null));
    }
}
