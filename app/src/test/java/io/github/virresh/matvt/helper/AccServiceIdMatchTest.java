package io.github.virresh.matvt.helper;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AccServiceIdMatchTest {

    private static final String SHORT = "io.github.virresh.matvt/.services.MouseEventService";

    @Test
    public void shortFormMatches() {
        assertTrue(AccServiceIdMatch.matches(SHORT, SHORT));
    }

    @Test
    public void fullyQualifiedFormsMatch() {
        assertTrue(AccServiceIdMatch.matches(SHORT,
                "io.github.virresh.matvt/io.github.virresh.matvt.services.MouseEventService"));
        assertTrue(AccServiceIdMatch.matches(SHORT,
                "io.github.virresh.matvt/.services.MouseEventService"));
    }

    @Test
    public void otherServicesAndNullsDoNotMatch() {
        assertFalse(AccServiceIdMatch.matches(SHORT,
                "flar2.homebutton/.a.i"));
        assertFalse(AccServiceIdMatch.matches(SHORT,
                "io.github.virresh.matvt/.services.OtherService"));
        assertFalse(AccServiceIdMatch.matches(SHORT, null));
        assertFalse(AccServiceIdMatch.matches(null, SHORT));
        // A longer id that merely ends with our class must not match.
        assertFalse(AccServiceIdMatch.matches(SHORT,
                "com.evil/io.github.virresh.matvt.services.MouseEventService"));
    }
}
