package io.github.virresh.matvt.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Checks the static control contract of the single minimal layout against the
 * phone release. One layout file serves portrait and landscape, so there is no
 * portrait/landscape drift by construction. This catches a dropped seekbar
 * range, a reintroduced bordered-window control, or a broken keyboard focus
 * chain without a device.
 */
public class PhoneControlsLayoutTest {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    private static final String APP_NS = "http://schemas.android.com/apk/res-auto";

    @Test
    public void singleLayoutServesBothOrientations() {
        assertTrue("portrait/landscape share one layout",
                layout().isFile());
        assertFalse("no land variant may drift from the single layout",
                new File("app/src/main/res/layout-land/activity_gui.xml").isFile());
    }

    @Test
    public void layoutHasPhoneSizingAndNoBorderControl() throws Exception {
        assertPhoneControls(layout());
    }

    @Test
    public void visibleAppNameIsCustomousable() throws Exception {
        File strings = new File("src/main/res/values/strings.xml");
        if (!strings.isFile()) {
            strings = new File("app/src/main/res/values/strings.xml");
        }
        assertTrue("strings.xml not found", strings.isFile());
        String raw;
        try {
            raw = new String(Files.readAllBytes(strings.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new AssertionError("cannot read " + strings, e);
        }
        assertTrue("launcher/application label must be exactly Customousable",
                raw.contains("<string name=\"app_name\">Customousable</string>"));
        assertFalse("old launcher name must be gone", raw.contains("Mouse for Android TV Toggle"));
    }

    @Test
    public void headerTitleFitsSmallScreen() throws Exception {
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            doc = factory.newDocumentBuilder().parse(layout());
        } catch (Exception e) {
            throw new AssertionError("cannot parse layout", e);
        }
        Element title = byId(doc, "tv_title");
        assertNotNull("header title is missing", title);
        assertEquals("header shows the visible app name",
                "Customousable", title.getAttributeNS(ANDROID_NS, "text"));
        // Long title must not clip at font scale 1.3 on a 480px-wide screen:
        // it wraps (max 2 lines) and shrinks down to 12sp via auto-size.
        assertEquals("title wraps instead of clipping", "2",
                title.getAttributeNS(ANDROID_NS, "maxLines"));
        assertEquals("uniform",
                title.getAttributeNS(APP_NS, "autoSizeTextType"));
        assertEquals("20sp", title.getAttributeNS(APP_NS, "autoSizeMaxTextSize"));
        assertEquals("12sp", title.getAttributeNS(APP_NS, "autoSizeMinTextSize"));
    }

    @Test
    public void focusOutlineLivesOnlyOnThePreviewWindow() throws Exception {
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            doc = factory.newDocumentBuilder().parse(layout());
        } catch (Exception e) {
            throw new AssertionError("cannot parse layout", e);
        }
        Element selector = byId(doc, "cursor_selector");
        assertNotNull("cursor selector row is missing", selector);
        // One focus stop for the whole row, but the row itself draws flat:
        // the white outline belongs to the preview window only.
        assertEquals("true", selector.getAttributeNS(ANDROID_NS, "focusable"));
        assertEquals("@android:color/transparent",
                selector.getAttributeNS(ANDROID_NS, "background"));
        assertFalse("no full-row focus frame may remain",
                selector.getAttributeNS(ANDROID_NS, "background").contains("row_focus"));
        // The framework's default focus fill is off: the only focus visual
        // is the preview-window outline, so focus never shifts the layout.
        assertEquals("false",
                selector.getAttributeNS(ANDROID_NS, "defaultFocusHighlightEnabled"));

        // Focused state chains row -> center column -> preview window.
        Element center = byId(doc, "cursor_center");
        assertNotNull("preview center column is missing", center);
        assertEquals("focus state must hop through the center column",
                "true", center.getAttributeNS(ANDROID_NS, "duplicateParentState"));

        Element box = byId(doc, "preview_box");
        assertNotNull("preview window is missing", box);
        assertEquals("@drawable/preview_focus",
                box.getAttributeNS(ANDROID_NS, "background"));
        assertEquals("preview mirrors the row's focused state",
                "true", box.getAttributeNS(ANDROID_NS, "duplicateParentState"));

        // Balanced centered cluster: bigger chevrons pulled next to the
        // preview window instead of pinned to the row edges.
        Element chevLeft = byId(doc, "chevron_left");
        Element chevRight = byId(doc, "chevron_right");
        assertEquals("36sp", chevLeft.getAttributeNS(ANDROID_NS, "textSize"));
        assertEquals("36sp", chevRight.getAttributeNS(ANDROID_NS, "textSize"));
        assertEquals("56dp", chevLeft.getAttributeNS(ANDROID_NS, "layout_width"));
        assertEquals("56dp", chevRight.getAttributeNS(ANDROID_NS, "layout_width"));

        // Role label under the cursor name, slightly smaller and gray.
        Element role = byId(doc, "cursor_role");
        assertNotNull("cursor role label is missing", role);
        assertEquals("Normal", role.getAttributeNS(ANDROID_NS, "text"));
        assertEquals("@color/gray_text", role.getAttributeNS(ANDROID_NS, "textColor"));
        assertEquals("13sp", role.getAttributeNS(ANDROID_NS, "textSize"));

        String raw;
        try {
            raw = new String(Files.readAllBytes(layout().toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new AssertionError("cannot read layout", e);
        }
        assertTrue("preview focus drawable must exist",
                raw.contains("@drawable/preview_focus"));
    }

    private static void assertPhoneControls(File layout) throws Exception {
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            doc = factory.newDocumentBuilder().parse(layout);
        } catch (Exception e) {
            throw new AssertionError("cannot parse " + layout, e);
        }

        Element size = byId(doc, "dsbar_mouse_size");
        assertNotNull("mouse size seekbar is missing", size);
        assertEquals("phone slider must expose 0..20", "20",
                size.getAttributeNS(ANDROID_NS, "max"));
        assertEquals("fresh-install phone default", "1",
                size.getAttributeNS(ANDROID_NS, "progress"));
        assertEquals("@id/cursor_selector",
                size.getAttributeNS(ANDROID_NS, "nextFocusUp"));
        assertEquals("@id/dsbar_mouse_scspeed",
                size.getAttributeNS(ANDROID_NS, "nextFocusDown"));

        Element scroll = byId(doc, "dsbar_mouse_scspeed");
        assertNotNull("scroll speed seekbar is missing", scroll);
        assertEquals("scroll speed keeps the shipped 0..20 range", "20",
                scroll.getAttributeNS(ANDROID_NS, "max"));
        assertEquals("scroll speed keeps the shipped default", "4",
                scroll.getAttributeNS(ANDROID_NS, "progress"));
        assertEquals("@id/dsbar_mouse_size",
                scroll.getAttributeNS(ANDROID_NS, "nextFocusUp"));

        // The bordered-window control is intentionally not shipped on the
        // phone fork, even though the stock phone APK still had it.
        assertNull("bordered-window checkbox must not be in the layout",
                byId(doc, "cb_border_window"));
        String raw;
        try {
            raw = new String(Files.readAllBytes(layout.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new AssertionError("cannot read " + layout, e);
        }
        assertFalse(raw.contains("cb_border_window"));
        assertFalse(raw.contains("Bordered Window"));

        // Cursor carousel: exactly one focus stop; chevrons are touch-only.
        Element selector = byId(doc, "cursor_selector");
        assertNotNull("cursor selector row is missing", selector);
        assertEquals("true", selector.getAttributeNS(ANDROID_NS, "focusable"));
        assertNotNull("cursor preview is missing", byId(doc, "cursor_preview"));
        assertNotNull("cursor name is missing", byId(doc, "cursor_name"));
        Element chevLeft = byId(doc, "chevron_left");
        Element chevRight = byId(doc, "chevron_right");
        assertNotNull("left chevron is missing", chevLeft);
        assertNotNull("right chevron is missing", chevRight);
        assertEquals("chevrons must not be D-pad stops",
                "false", chevLeft.getAttributeNS(ANDROID_NS, "focusable"));
        assertEquals("chevrons must not be D-pad stops",
                "false", chevRight.getAttributeNS(ANDROID_NS, "focusable"));
        // No spinner popup left to trap D-pad focus.
        assertNull("icon spinner must be gone", byId(doc, "sp_mouse_icon"));
        assertFalse(raw.contains("sp_mouse_icon"));

        Element disable = byId(doc, "cb_disable_bossKey");
        assertNotNull("disable-activation checkbox is missing", disable);
        assertEquals("Disable activation", disable.getAttributeNS(ANDROID_NS, "text"));

        Element override = byId(doc, "cb_override");
        assertNotNull("override-activation checkbox is missing", override);
        assertEquals("Override activation key", override.getAttributeNS(ANDROID_NS, "text"));
        assertNotNull("override container", byId(doc, "boss_override"));
        assertNotNull("match-mode group", byId(doc, "rg_match_mode"));
        assertNotNull("key-code radio", byId(doc, "rb_match_mode_keycode"));
        assertNotNull("scan-code radio", byId(doc, "rb_match_mode_scancode"));
        assertNotNull("override edit field", byId(doc, "et_override"));
        assertNotNull("capture button", byId(doc, "bt_capture"));
        assertNotNull("save button", byId(doc, "bt_override"));
        assertNotNull("capture status", byId(doc, "tv_capture_status"));
        assertNotNull("status summary", byId(doc, "tv_status_summary"));
        assertTrue("capture button text must remain",
                raw.contains("Capture key"));
        assertTrue("numeric entry hint must remain",
                raw.contains("(Default: 164)"));

        // Explicit linear focus chain with no wrap: each row names its
        // neighbours; boundaries keep platform-default (focus stays put).
        assertFocusLink(doc, "cursor_selector", "dsbar_mouse_size");
        assertFocusLink(doc, "dsbar_mouse_size", "dsbar_mouse_scspeed");
        assertFocusLink(doc, "dsbar_mouse_scspeed", "cb_disable_bossKey");
        assertFocusLink(doc, "cb_disable_bossKey", "cb_override");
        assertFocusLink(doc, "cb_override", "rb_match_mode_keycode");
        assertFocusLink(doc, "rb_match_mode_keycode", "rb_match_mode_scancode");
        assertFocusLink(doc, "rb_match_mode_scancode", "et_override");
        assertFocusLink(doc, "et_override", "bt_capture");
        assertFocusLink(doc, "bt_capture", "bt_override");
    }

    private static void assertFocusLink(Document doc, String from, String to) {
        Element src = byId(doc, from);
        assertNotNull(from + " is missing", src);
        assertEquals("linear D-pad chain " + from + " down -> " + to, "@id/" + to,
                src.getAttributeNS(ANDROID_NS, "nextFocusDown"));
        Element dst = byId(doc, to);
        assertNotNull(to + " is missing", dst);
        assertEquals("linear D-pad chain " + to + " up -> " + from, "@id/" + from,
                dst.getAttributeNS(ANDROID_NS, "nextFocusUp"));
    }

    private static Element byId(Document doc, String idSuffix) {
        NodeList nodes = doc.getElementsByTagName("*");
        String expected = "@+id/" + idSuffix;
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (expected.equals(element.getAttributeNS(ANDROID_NS, "id"))) {
                return element;
            }
        }
        return null;
    }

    private static File layout() {
        File file = new File("src/main/res/layout/activity_gui.xml");
        if (!file.isFile()) {
            file = new File("app/src/main/res/layout/activity_gui.xml");
        }
        assertTrue("Layout not found: " + file.getAbsolutePath(), file.isFile());
        return file;
    }
}
