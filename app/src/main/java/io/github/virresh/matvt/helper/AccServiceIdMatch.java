package io.github.virresh.matvt.helper;

/**
 * Narrow matcher for the accessibility-service id check.
 *
 * <p>The settings screen compares the short {@code package/.Service} id
 * against {@link android.accessibilityservice.AccessibilityServiceInfo#getId()}.
 * On this Android 13 build the reported id carries the fully qualified class
 * name, so the exact comparison misses the running service (false
 * "Not Running" label). This accepts the short form plus the two qualified
 * spellings and nothing else; it never touches preferences or the engine.</p>
 */
public final class AccServiceIdMatch {

    private AccServiceIdMatch() {
    }

    /**
     * @param shortId    e.g. {@code pkg/.services.MouseEventService}.
     * @param reportedId value of {@code AccessibilityServiceInfo.getId()}.
     */
    public static boolean matches(String shortId, String reportedId) {
        if (shortId == null || reportedId == null) {
            return false;
        }
        if (shortId.equals(reportedId)) {
            return true;
        }
        int slash = shortId.indexOf('/');
        if (slash < 0 || slash + 1 >= shortId.length()) {
            return false;
        }
        String pkg = shortId.substring(0, slash);
        String cls = shortId.substring(slash + 1);
        String shortCls = cls.startsWith(".") ? cls : "." + cls;
        // Fully qualified spellings seen on newer builds:
        // pkg/pkg + shortCls and pkg + shortCls.
        String[] candidates = {
                shortId,
                pkg + "/" + pkg + shortCls,
                pkg + "/" + shortCls,
        };
        for (String candidate : candidates) {
            if (candidate.equals(reportedId)) {
                return true;
            }
        }
        return false;
    }
}
