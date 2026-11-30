package io.github.virresh.matvt.services;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import io.github.virresh.matvt.BuildConfig;
import io.github.virresh.matvt.engine.impl.KeyEventMatcher;
import io.github.virresh.matvt.engine.impl.MouseEmulationEngine;
import io.github.virresh.matvt.engine.impl.PointerControl;
import io.github.virresh.matvt.helper.Helper;
import io.github.virresh.matvt.helper.KeyCaptureState;
import io.github.virresh.matvt.view.OverlayView;

import static io.github.virresh.matvt.engine.impl.MouseEmulationEngine.bossKey;
import static io.github.virresh.matvt.engine.impl.MouseEmulationEngine.scrollSpeed;

public class MouseEventService extends AccessibilityService {

    private static final String TAG_NAME = "MATVT_SERVICE";

    private MouseEmulationEngine mEngine;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent accessibilityEvent) {}

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        super.onKeyEvent(event);
        Log.i(TAG_NAME, "MATVT Received Key => " + event.getKeyCode()
                + ", Action => " + event.getAction()
                + ", Repetition value => " + event.getRepeatCount()
                + ", Scan code => " + event.getScanCode());
        if (KeyCaptureState.isCaptureArmed()) {
            // The settings screen is recording the real event. Do not consume
            // it here (including the currently configured boss/D-Pad keys).
            return false;
        }
        if (Helper.isAnotherServiceInstalled(this) &&
                event.getKeyCode() == KeyEvent.KEYCODE_HOME) return true;
        if (Helper.isOverlayDisabled(this)) return false;
        return mEngine.perform(event);
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        if (mEngine != null) {
            mEngine.shutdown();
            mEngine = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG_NAME, "Starting service initialization sequence. App version "
                + BuildConfig.VERSION_NAME);
        // Applies the one-shot phone size/border migration even if the user
        // has not opened the settings screen since upgrading.
        Helper.migratePhoneControls(getApplicationContext());
        bossKey = KeyEvent.KEYCODE_VOLUME_MUTE;
        MouseEmulationEngine.bossKeyMode = KeyEventMatcher.MODE_KEYCODE;
        // The bordered-window control was removed with the phone controls port.
        // Keep the engine's edge-clamp branch unreachable so a stale persisted
        // MOUSE_BORDERED=true (or a future downgrade) cannot affect movement.
        PointerControl.isBordered = false;
        scrollSpeed = Helper.getScrollSpeed(this);
        MouseEmulationEngine.isBossKeyDisabled = Helper.isBossKeyDisabled(this);
        if (Helper.isOverriding(this)) {
            bossKey = Helper.getOverrideValue(this);
            MouseEmulationEngine.bossKeyMode = Helper.getOverrideMode(this);
        }
        if (Settings.canDrawOverlays(this)) init();
    }

    private void init() {
        OverlayView mOverlayView = new OverlayView(this);
        AccessibilityServiceInfo asi = this.getServiceInfo();
        if (asi != null) {
            asi.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            this.setServiceInfo(asi);
        }
        Log.i(TAG_NAME, "Configuration -- Scroll Speed " + scrollSpeed);
        Log.i(TAG_NAME, "Configuration -- Boss Key Disabled "
                + MouseEmulationEngine.isBossKeyDisabled);
        Log.i(TAG_NAME, "Configuration -- Is Bordered " + PointerControl.isBordered);
        Log.i(TAG_NAME, "Configuration -- Boss Key value " + bossKey
                + " (match by " + MouseEmulationEngine.bossKeyMode + ")");
        mEngine = new MouseEmulationEngine(this, mOverlayView);
        mEngine.init(this);
    }
}
