package io.github.virresh.matvt.helper;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;

import java.util.List;

import io.github.virresh.matvt.engine.impl.KeyEventMatcher;

public class Helper {

    public static final String PREFS_ID = "MATVT";
    static final String PREF_KEY_CB_OVERRIDE_STAT = "CB_OVERRIDE_STAT";
    static final String PREF_KEY_CB_OVERRIDE_VAL = "CB_OVERRIDE_VAL";
    public static final String PREF_KEY_CB_OVERRIDE_MODE = "CB_OVERRIDE_MODE";
    public static final String PREF_KEY_CB_OVERRIDE_KEYCODE = "CB_OVERRIDE_KEYCODE";
    public static final String PREF_KEY_CB_OVERRIDE_SCANCODE = "CB_OVERRIDE_SCANCODE";
    public static final String PREF_KEY_MOUSE_ICON = "MOUSE_ICON";
    public static final String PREF_KEY_MOUSE_SIZE = "MOUSE_SIZE";
    static final String PREF_KEY_SCROLL_SPEED = "SCROLL_SPEED";
    static final String PREF_KEY_MOUSE_BORDERED = "MOUSE_BORDERED";
    static final String PREF_KEY_CB_DISABLE_BOSSKEY = "DISABLE_BOSSKEY";
    /** One-shot marker for the catfork.3 phone-sizing and border migration. */
    public static final String PREF_KEY_PHONE_CONTROLS_MIGRATED = "PHONE_CONTROLS_MIGRATED";

    /** KeyEvent.KEYCODE_MUTE, the upstream default activation key. */
    public static final int DEFAULT_OVERRIDE_KEYCODE = 164;

    public static boolean isAccessibilityDisabled(Context ctx) {
        return !isAccServiceInstalled(ctx.getPackageName() + "/.services.MouseEventService", ctx);
    }

    public static boolean isAnotherServiceInstalled(Context ctx) {
        String fireTVSettings = "com.wolf.firetvsettings/.main.services.HomeService";
        String buttonMapper = "flar2.homebutton/.a.i";
        return isAccServiceInstalled(fireTVSettings, ctx) || isAccServiceInstalled(buttonMapper, ctx);
    }

    public static boolean isAccServiceInstalled(String serviceId, Context ctx) {
        AccessibilityManager am = (AccessibilityManager) ctx.getSystemService(Context.ACCESSIBILITY_SERVICE);
        List<AccessibilityServiceInfo> runningServices = null;
        if (am != null)  runningServices = am.getEnabledAccessibilityServiceList(AccessibilityEvent.TYPES_ALL_MASK);
        if (runningServices != null) {
            for (AccessibilityServiceInfo service : runningServices)
                if (AccServiceIdMatch.matches(serviceId, service.getId())) return true;
        }
        return false;
    }

    public static boolean isOverlayDisabled(Context ctx) {
        return !Settings.canDrawOverlays(ctx);
    }

    public static boolean isOverriding(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID,
                Context.MODE_PRIVATE);
        return sp.getBoolean(PREF_KEY_CB_OVERRIDE_STAT, false);
    }

    @SuppressLint("ApplySharedPref")
    public static void setOverrideStatus(Context ctx, boolean val) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        editor.putBoolean(PREF_KEY_CB_OVERRIDE_STAT, val);
        editor.commit();
    }

    public static int getOverrideValue(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        return sp.getInt(PREF_KEY_CB_OVERRIDE_VAL, DEFAULT_OVERRIDE_KEYCODE);
    }

    @SuppressLint("ApplySharedPref")
    public static void setOverrideValue(Context ctx, int val) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        editor.putInt(PREF_KEY_CB_OVERRIDE_VAL, val);
        editor.commit();
    }

    /**
     * Legacy installs have no mode preference and therefore keep the original
     * key-code behaviour. Only an explicit scancode choice changes matching.
     */
    public static String getOverrideMode(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        return KeyEventMatcher.normalizeMode(
                sp.getString(PREF_KEY_CB_OVERRIDE_MODE, KeyEventMatcher.MODE_KEYCODE));
    }

    /** Last captured key code; falls back to the legacy value on upgrade. */
    public static int getCapturedKeyCode(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        return sp.getInt(PREF_KEY_CB_OVERRIDE_KEYCODE,
                sp.getInt(PREF_KEY_CB_OVERRIDE_VAL, DEFAULT_OVERRIDE_KEYCODE));
    }

    /** Last captured scan code, or 0 when no hardware scan code was seen. */
    public static int getCapturedScanCode(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        return sp.getInt(PREF_KEY_CB_OVERRIDE_SCANCODE, 0);
    }

    /**
     * Stores the selected mode and value together with both captured fields.
     * The selected value is also written to the legacy CB_OVERRIDE_VAL slot so
     * the preference remains readable by older builds while it is in key-code
     * mode. Downgrading while scancode mode is active is not supported.
     */
    @SuppressLint("ApplySharedPref")
    public static void saveOverride(Context ctx, String mode, int selectedCode,
                                    int capturedKeyCode, int capturedScanCode) {
        String normalizedMode = KeyEventMatcher.normalizeMode(mode);
        int keyCode = capturedKeyCode > 0 ? capturedKeyCode : DEFAULT_OVERRIDE_KEYCODE;
        int scanCode = capturedScanCode > 0 ? capturedScanCode : 0;
        if (KeyEventMatcher.isScanCodeMode(normalizedMode)) {
            scanCode = selectedCode;
        } else {
            keyCode = selectedCode;
        }
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        editor.putString(PREF_KEY_CB_OVERRIDE_MODE, normalizedMode);
        editor.putInt(PREF_KEY_CB_OVERRIDE_VAL, selectedCode);
        editor.putInt(PREF_KEY_CB_OVERRIDE_KEYCODE, keyCode);
        editor.putInt(PREF_KEY_CB_OVERRIDE_SCANCODE, scanCode);
        editor.commit();
    }

    public static String getMouseIconPref(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        // Must match CursorChoices.DEFAULT so a fresh install resolves to the
        // static Default pointer through StaticCursors.
        return sp.getString(PREF_KEY_MOUSE_ICON, "Default");
    }

    @SuppressLint("ApplySharedPref")
    public static void setMouseIconPref(Context ctx, String val) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        editor.putString(PREF_KEY_MOUSE_ICON, val);
        editor.commit();
    }

    public static int getMouseSizePref(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        return sp.getInt(PREF_KEY_MOUSE_SIZE, CursorSizing.PHONE_DEFAULT_MOUSE_SIZE_STEP);
    }

    @SuppressLint("ApplySharedPref")
    public static void setMouseSizePref(Context ctx, int val) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        editor.putInt(PREF_KEY_MOUSE_SIZE, val);
        editor.commit();
    }

    public static int getScrollSpeed(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        return sp.getInt(PREF_KEY_SCROLL_SPEED, 4);
    }

    @SuppressLint("ApplySharedPref")
    public static void setScrollSpeed(Context ctx, int val) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        editor.putInt(PREF_KEY_SCROLL_SPEED, val);
        editor.commit();
    }


    /**
     * One-shot migration for the catfork.3 phone controls.
     *
     * <p>catfork.2 exposed five mouse-size positions at 50 px each. The phone
     * release uses 21 positions at 10 px each, so remap the old position to the
     * phone grid while preserving the drawn size (the old 250 px maximum clamps
     * to the phone's 210 px maximum). The bordered-window control was removed;
     * force its persisted value to false so an old "true" cannot re-enable the
     * TV edge-clamping behaviour. No other preference is touched.</p>
     */
    @SuppressLint("ApplySharedPref")
    public static void migratePhoneControls(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        boolean changed = false;
        if (!sp.getBoolean(PREF_KEY_PHONE_CONTROLS_MIGRATED, false)) {
            if (sp.contains(PREF_KEY_MOUSE_SIZE)) {
                int stored = sp.getInt(PREF_KEY_MOUSE_SIZE,
                        CursorSizing.PHONE_DEFAULT_MOUSE_SIZE_STEP);
                editor.putInt(PREF_KEY_MOUSE_SIZE,
                        CursorSizing.migrateLegacyMouseSizeStep(stored));
                changed = true;
            }
            editor.putBoolean(PREF_KEY_PHONE_CONTROLS_MIGRATED, true);
            changed = true;
        }
        // Run this even after the one-shot migration: a downgrade or a restored
        // catfork.2 preference file may still carry MOUSE_BORDERED=true.
        if (sp.getBoolean(PREF_KEY_MOUSE_BORDERED, false)) {
            editor.putBoolean(PREF_KEY_MOUSE_BORDERED, false);
            changed = true;
        }
        if (changed) {
            editor.commit();
        }
    }

    @SuppressLint("ApplySharedPref")
    public static void setBossKeyDisabled(Context ctx, Boolean val) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        editor.putBoolean(PREF_KEY_CB_DISABLE_BOSSKEY, val);
        editor.commit();
    }

    public static boolean isBossKeyDisabled(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_ID, Context.MODE_PRIVATE);
        return sp.getBoolean(PREF_KEY_CB_DISABLE_BOSSKEY, false);
    }

}
