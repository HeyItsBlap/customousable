package io.github.virresh.matvt.gui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import io.github.virresh.matvt.R;
import io.github.virresh.matvt.engine.impl.KeyEventMatcher;
import io.github.virresh.matvt.engine.impl.MouseEmulationEngine;
import io.github.virresh.matvt.helper.CursorChoices;
import io.github.virresh.matvt.helper.CursorPreviewRole;
import io.github.virresh.matvt.helper.CursorSizing;
import io.github.virresh.matvt.helper.Helper;
import io.github.virresh.matvt.helper.KeyCaptureState;
import io.github.virresh.matvt.view.StaticCursors;

import static io.github.virresh.matvt.engine.impl.MouseEmulationEngine.scrollSpeed;

public class GuiActivity extends AppCompatActivity {
    private boolean freshStart = false;
    private boolean initialFocusDone = false;

    CountDownTimer repopulate;
    CheckBox cb_override, cb_disable_bossKey;
    TextView tv_status_summary;
    Button gui_setup_perm;

    EditText et_override;
    Button bt_override;
    Button bt_capture;
    LinearLayout boss_override;
    RadioGroup rg_match_mode;
    RadioButton rb_match_mode_keycode;
    RadioButton rb_match_mode_scancode;
    TextView tv_capture_status;

    View cursor_selector;
    CursorPreviewView cursor_preview;
    TextView cursor_name;
    TextView cursor_role;
    View chevron_left;
    View chevron_right;
    TextView tv_size_value;
    TextView tv_scroll_value;
    SeekBar dsbar_mouse_size;
    SeekBar dsbar_scroll_speed;

    public static int ACTION_MANAGE_OVERLAY_PERMISSION_REQUEST_CODE = 701;
    public static int ACTION_ACCESSIBILITY_PERMISSION_REQUEST_CODE = 702;

    private static final String STATE_FOCUS_ID = "focus_view_id";
    private static final String STATE_CAPTURE_ARMED = "capture_armed";
    private static final String STATE_PREVIEW_ROLE = "preview_scroll_role";
    /** Capture auto-disarm: every key DOWN captures by design, so a D-pad-only
     * user gets an explicit, announced way out without sacrificing Back. */
    private static final long CAPTURE_TIMEOUT_MS = 10_000L;

    private boolean captureArmed = false;
    private int capturedKeyCode;
    private int capturedScanCode;
    private boolean captureAwaitingUp = false;
    private int capturedKeyAwaitingUp = 0;
    private CountDownTimer captureTimeout;

    private String currentChoice = CursorChoices.DEFAULT;
    /** View-only preview role: true shows the Scroll variant of the current
     * choice. Never persisted to preferences and never touches the engine. */
    private boolean previewScrollRole = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        freshStart = savedInstanceState == null;
        // Must run before the seekbars and service read the persisted values.
        Helper.migratePhoneControls(getApplicationContext());
        setContentView(R.layout.activity_gui);
        tv_status_summary = findViewById(R.id.tv_status_summary);
        gui_setup_perm = findViewById(R.id.gui_setup_perm);
        boss_override = findViewById(R.id.boss_override);

        bt_override = findViewById(R.id.bt_override);
        bt_capture = findViewById(R.id.bt_capture);
        et_override = findViewById(R.id.et_override);
        cb_override = findViewById(R.id.cb_override);
        rg_match_mode = findViewById(R.id.rg_match_mode);
        rb_match_mode_keycode = findViewById(R.id.rb_match_mode_keycode);
        rb_match_mode_scancode = findViewById(R.id.rb_match_mode_scancode);
        tv_capture_status = findViewById(R.id.tv_capture_status);

        cb_disable_bossKey = findViewById(R.id.cb_disable_bossKey);

        cursor_selector = findViewById(R.id.cursor_selector);
        cursor_preview = findViewById(R.id.cursor_preview);
        cursor_name = findViewById(R.id.cursor_name);
        cursor_role = findViewById(R.id.cursor_role);
        chevron_left = findViewById(R.id.chevron_left);
        chevron_right = findViewById(R.id.chevron_right);
        tv_size_value = findViewById(R.id.tv_size_value);
        tv_scroll_value = findViewById(R.id.tv_scroll_value);
        dsbar_mouse_size = findViewById(R.id.dsbar_mouse_size);
        dsbar_scroll_speed = findViewById(R.id.dsbar_mouse_scspeed);

        showBossLayout(cb_override.isChecked());
        cb_override.setOnCheckedChangeListener((compoundButton, b) -> {
            showBossLayout(b);
            if (b && et_override != null && et_override.getText().toString().isEmpty()) {
                int value = isScanSelected() ? capturedScanCode : capturedKeyCode;
                if (value > 0) et_override.setText(String.valueOf(value));
            }
            refreshEngineOverrideSetting();
        });

        bt_override.setOnClickListener(view -> saveOverrideFromUi());

        if (bt_capture != null) {
            bt_capture.setOnClickListener(view -> toggleCapture());
        }
        if (rg_match_mode != null) {
            rg_match_mode.setOnCheckedChangeListener((group, checkedId) -> onMatchModeChanged());
        }

        // Cursor carousel: one focus stop. LEFT/RIGHT cycles the ten choices
        // and live-applies with the existing persistence semantics; CENTER
        // toggles the Normal/Scroll preview role only (view-only: the
        // persisted choice and the real overlay mode never change).
        cursor_selector.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                    || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) {
                    return false;
                }
                cycleCursor(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                    || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                // Both edges are consumed: the first key-down toggles once
                // (repeats ignored), and the key-up is swallowed so the
                // framework never fires a second performClick toggle. Touch
                // and TalkBack taps still toggle once via the click listener.
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (CursorPreviewRole.shouldTogglePreview(
                            event.getAction(), event.getRepeatCount())) {
                        togglePreviewRole(v);
                    }
                    return true;
                }
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    return true;
                }
                return false;
            }
            return false;
        });
        // A tap anywhere on the row (including the preview window) toggles
        // the preview role; the chevrons have their own touch handlers.
        cursor_selector.setOnClickListener(this::togglePreviewRole);
        chevron_left.setOnClickListener(v -> cycleCursor(false));
        chevron_right.setOnClickListener(v -> cycleCursor(true));

        // EditText hijacks LEFT/RIGHT for its text cursor (stock behavior), so
        // only UP/DOWN are intercepted here to leave the field.
        et_override.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) {
                return false;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                View up = v.focusSearch(View.FOCUS_UP);
                if (up != null) up.requestFocus();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                View down = v.focusSearch(View.FOCUS_DOWN);
                if (down != null) down.requestFocus();
                return true;
            }
            return false;
        });

        dsbar_mouse_size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    // do not do anything if the progress change was done programmatically
                    Context ctx = getApplicationContext();
                    Helper.setMouseSizePref(ctx, progress);
                }
                updateSizeLabel(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        dsbar_scroll_speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    // do not do anything if the progress change was done programmatically
                    Context ctx = getApplicationContext();
                    Helper.setScrollSpeed(ctx, progress);
                    scrollSpeed = progress;
                }
                updateScrollLabel(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        cb_disable_bossKey.setOnCheckedChangeListener(((compoundButton, value) -> {
            Helper.setBossKeyDisabled(getApplicationContext(), value);
            MouseEmulationEngine.isBossKeyDisabled = value;
        }));

        if (savedInstanceState != null) {
            // Rotation restores the view-only preview role before the first
            // render; the persisted cursor choice itself is untouched.
            previewScrollRole =
                    savedInstanceState.getBoolean(STATE_PREVIEW_ROLE, false);
        }
        checkValues();
        populateText();
        gui_setup_perm.setOnClickListener(view -> askPermissions());

        if (freshStart && gui_setup_perm.getVisibility() != View.VISIBLE) {
            // Fixed start destination: with no setup action showing, D-pad
            // starts on the cursor selector instead of nowhere. The posted
            // attempt usually runs before the window is focused and fails
            // silently; onWindowFocusChanged and onResume retry until one
            // succeeds, and the DOWN key remains a fallback.
            cursor_selector.post(this::tryInitialFocus);
        }

        if (savedInstanceState != null) {
            if (savedInstanceState.getBoolean(STATE_CAPTURE_ARMED, false)) {
                // Rotation while armed re-arms; the staged key (if any) was
                // already written to the EditText by finishCapture.
                toggleCapture();
            }
            int focusId = savedInstanceState.getInt(STATE_FOCUS_ID, View.NO_ID);
            if (focusId != View.NO_ID) {
                View target = findViewById(focusId);
                if (target != null && target.isShown()
                        && target.getVisibility() == View.VISIBLE) {
                    target.post(target::requestFocus);
                }
            }
        }
        updateSelectorAccessibility();
    }

    /** Show a persisted or newly cycled choice immediately, no restart. */
    private void applyCursorChoice(String choice) {
        currentChoice = choice;
        Context ctx = getApplicationContext();
        Helper.setMouseIconPref(ctx, choice);
        renderCurrentPreview();
        cursor_name.setText(choice);
        updateSelectorAccessibility();
    }

    /**
     * Draw the current choice in the current preview role. The Scroll role is
     * view-only: static choices show the shared generic scroll asset and
     * animated packs show their own scroll timeline, but nothing here writes
     * a preference or touches the emulation engine.
     */
    private void renderCurrentPreview() {
        if (previewScrollRole
                && CursorPreviewRole.usesGenericScrollAsset(currentChoice)) {
            cursor_preview.bindStatic(
                    R.drawable.cursor_scroll_vertical, false);
        } else {
            String pack = CursorChoices.packForChoice(currentChoice);
            if (pack != null) {
                cursor_preview.bindAnimated(pack, previewScrollRole);
            } else {
                cursor_preview.bindStatic(
                        StaticCursors.resFor(currentChoice, R.drawable.pointer),
                        StaticCursors.isSmooth(currentChoice));
            }
        }
        if (cursor_role != null) {
            cursor_role.setText(CursorPreviewRole.roleLabel(previewScrollRole));
        }
    }

    /**
     * Toggle the Normal/Scroll preview role. Browsing choices never resets
     * the role, so scroll variants can be compared across icons. While key
     * capture is armed (or its key-up is still pending) the toggle is
     * ignored so the captured key always wins.
     */
    private void togglePreviewRole(View source) {
        if (captureArmed || captureAwaitingUp) {
            return;
        }
        previewScrollRole = !previewScrollRole;
        renderCurrentPreview();
        updateSelectorAccessibility();
        if (source != null) {
            source.announceForAccessibility(
                    CursorPreviewRole.announcement(currentChoice, previewScrollRole));
        }
    }

    private void cycleCursor(boolean forward) {
        if (captureArmed || captureAwaitingUp) {
            return;
        }
        applyCursorChoice(forward
                ? CursorChoices.next(currentChoice)
                : CursorChoices.previous(currentChoice));
    }

    private void updateSelectorAccessibility() {
        if (cursor_selector != null) {
            cursor_selector.setContentDescription(
                    CursorPreviewRole.announcement(currentChoice, previewScrollRole));
        }
    }

    private void updateSizeLabel(int step) {
        if (tv_size_value != null) {
            tv_size_value.setText(CursorSizing.cursorSizePx(step) + " px");
        }
    }

    private void updateScrollLabel(int speed) {
        if (tv_scroll_value != null) {
            tv_scroll_value.setText(String.valueOf(speed));
        }
    }

    private void checkValues() {
        Context ctx = getApplicationContext();
        capturedKeyCode = Helper.getCapturedKeyCode(ctx);
        capturedScanCode = Helper.getCapturedScanCode(ctx);
        boolean scanMode = KeyEventMatcher.isScanCodeMode(Helper.getOverrideMode(ctx));
        if (rb_match_mode_scancode != null) {
            rb_match_mode_scancode.setChecked(scanMode);
        }
        if (rb_match_mode_keycode != null) {
            rb_match_mode_keycode.setChecked(!scanMode);
        }
        String val = String.valueOf(Helper.getOverrideValue(ctx));
        if (Helper.isOverriding(ctx)) {
            cb_override.setChecked(true);
            et_override.setText(val);
        }
        updateCaptureStatus();
        currentChoice = CursorChoices.at(CursorChoices.indexOf(Helper.getMouseIconPref(ctx)));
        applyCursorChoice(currentChoice);

        int mouseSize = CursorSizing.clampMouseSizeStep(Helper.getMouseSizePref(ctx));
        dsbar_mouse_size.setProgress(Math.min(mouseSize, dsbar_mouse_size.getMax()));
        updateSizeLabel(dsbar_mouse_size.getProgress());

        int scrollSpeed = Helper.getScrollSpeed(ctx);
        dsbar_scroll_speed.setProgress(Math.max(Math.min(scrollSpeed, dsbar_scroll_speed.getMax()), 0));
        updateScrollLabel(dsbar_scroll_speed.getProgress());

        boolean bossKeyStatus = Helper.isBossKeyDisabled(ctx);
        cb_disable_bossKey.setChecked(bossKeyStatus);
    }

    private void showBossLayout(boolean status) {
        if (status) boss_override.setVisibility(View.VISIBLE);
        else boss_override.setVisibility(View.GONE);
    }

    private boolean isScanSelected() {
        return rb_match_mode_scancode != null && rb_match_mode_scancode.isChecked();
    }

    private String currentMode() {
        return isScanSelected() ? KeyEventMatcher.MODE_SCANCODE : KeyEventMatcher.MODE_KEYCODE;
    }

    /**
     * Arm one-shot capture of the next hardware key press. Pressing the button
     * again cancels, so every key (including Back) can be captured. A 10 s
     * timeout disarms automatically and discards nothing saved: the staged
     * EditText value and SAVE semantics are unchanged.
     */
    private void toggleCapture() {
        if (captureArmed) {
            disarmCapture();
            updateCaptureStatus();
            return;
        }
        captureArmed = true;
        captureAwaitingUp = false;
        capturedKeyAwaitingUp = 0;
        KeyCaptureState.setCaptureArmed(true);
        if (bt_capture != null) bt_capture.setText("Listening…");
        if (et_override != null) et_override.clearFocus();
        updateCaptureStatus();
        startCaptureTimeout();
    }

    private void disarmCapture() {
        captureArmed = false;
        captureAwaitingUp = false;
        capturedKeyAwaitingUp = 0;
        KeyCaptureState.setCaptureArmed(false);
        stopCaptureTimeout();
        if (bt_capture != null) bt_capture.setText("Capture key");
    }

    private void startCaptureTimeout() {
        stopCaptureTimeout();
        captureTimeout = new CountDownTimer(CAPTURE_TIMEOUT_MS, CAPTURE_TIMEOUT_MS) {
            @Override
            public void onTick(long l) { }
            @Override
            public void onFinish() {
                if (captureArmed) {
                    disarmCapture();
                    updateCaptureStatus();
                    Toast.makeText(GuiActivity.this,
                            "Capture timed out. Nothing was changed.",
                            Toast.LENGTH_SHORT).show();
                }
            }
        };
        captureTimeout.start();
    }

    private void stopCaptureTimeout() {
        if (captureTimeout != null) {
            captureTimeout.cancel();
            captureTimeout = null;
        }
    }

    private void finishCapture(KeyEvent event) {
        capturedKeyCode = event.getKeyCode();
        capturedScanCode = event.getScanCode();

        boolean scan = isScanSelected();
        if (scan && capturedScanCode <= 0) {
            // Some framework-injected events have no Linux scan code. Falling
            // back avoids saving a match value that can never be seen.
            if (rb_match_mode_keycode != null) rb_match_mode_keycode.setChecked(true);
            scan = false;
            Toast.makeText(this, "No scan code for this key; using key code.",
                    Toast.LENGTH_SHORT).show();
        } else if (!scan && capturedKeyCode <= 0 && capturedScanCode > 0) {
            if (rb_match_mode_scancode != null) rb_match_mode_scancode.setChecked(true);
            scan = true;
        }

        if (et_override != null) {
            et_override.setText(String.valueOf(scan ? capturedScanCode : capturedKeyCode));
        }
        captureArmed = false;
        stopCaptureTimeout();
        // Keep the service passing keys through until the matching ACTION_UP
        // has also been consumed by the activity. Use a boolean because a
        // vendor/scan-only key can legitimately report key code 0.
        captureAwaitingUp = true;
        capturedKeyAwaitingUp = event.getKeyCode();
        if (bt_capture != null) bt_capture.setText("Capture key");
        updateCaptureStatus();
        Toast.makeText(this, "Captured. Tap Save to apply.", Toast.LENGTH_SHORT).show();
    }

    private void onMatchModeChanged() {
        if (et_override == null) return;
        int value = isScanSelected() ? capturedScanCode : capturedKeyCode;
        et_override.setText(value > 0 ? String.valueOf(value) : "");
        updateCaptureStatus();
    }

    /**
     * The accessibility service is normally in the same process. Apply the
     * effective setting immediately instead of waiting for a service restart.
     * When override is off, the upstream default mute key is restored.
     */
    private void refreshEngineOverrideSetting() {
        if (cb_override != null && cb_override.isChecked()) {
            MouseEmulationEngine.bossKeyMode = Helper.getOverrideMode(this);
            MouseEmulationEngine.bossKey = Helper.getOverrideValue(this);
        } else {
            MouseEmulationEngine.bossKeyMode = KeyEventMatcher.MODE_KEYCODE;
            MouseEmulationEngine.bossKey = KeyEvent.KEYCODE_VOLUME_MUTE;
        }
    }

    private void updateCaptureStatus() {
        if (tv_capture_status == null) return;
        if (captureArmed) {
            tv_capture_status.setText(
                    "Listening for the next hardware key… any key captures, "
                            + "including Back. Times out in 10 s.");
            return;
        }
        Context ctx = getApplicationContext();
        int saved = Helper.getOverrideValue(ctx);
        boolean persistedScan = KeyEventMatcher.isScanCodeMode(Helper.getOverrideMode(ctx));
        String savedMode = persistedScan ? "scan code" : "key code";
        String savedText = saved > 0 ? String.valueOf(saved) : "not set";
        String scanText = capturedScanCode > 0 ? String.valueOf(capturedScanCode) : "unavailable (0)";
        StringBuilder status = new StringBuilder()
                .append("Saved: ").append(savedMode).append(' ').append(savedText)
                .append("\nKey code: ").append(capturedKeyCode)
                .append(" | scan code: ").append(scanText);
        if (persistedScan != isScanSelected()) {
            status.append("\nTap Save to apply the selected mode.");
        }
        tv_capture_status.setText(status.toString());
    }

    private void saveOverrideFromUi() {
        String dat = et_override.getText().toString().replaceAll("[^0-9]", "");
        int value;
        if (dat.isEmpty()) {
            if (isScanSelected()) {
                if (capturedScanCode <= 0) {
                    Toast.makeText(this, "No scan code captured. Press Capture key first.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                value = capturedScanCode;
            } else {
                value = capturedKeyCode > 0 ? capturedKeyCode : Helper.DEFAULT_OVERRIDE_KEYCODE;
            }
        } else {
            try {
                value = Integer.parseInt(dat);
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Code is too large.", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (value <= 0) {
            Toast.makeText(this, "Code must be greater than 0.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (isScanSelected()) capturedScanCode = value;
        else capturedKeyCode = value;

        String mode = currentMode();
        Helper.setOverrideStatus(this, cb_override.isChecked());
        Helper.saveOverride(this, mode, value, capturedKeyCode, capturedScanCode);
        refreshEngineOverrideSetting();
        et_override.setText(String.valueOf(value));
        updateCaptureStatus();

        String label = KeyEventMatcher.isScanCodeMode(mode) ? "scan code" : "key code";
        String enabled = cb_override.isChecked() ? "" : " (override is off)";
        Toast.makeText(this, "Activation " + label + ": " + value + enabled,
                Toast.LENGTH_SHORT).show();
        // Keep D-pad context on the action just taken.
        bt_override.post(() -> {
            if (bt_override.isShown()) bt_override.requestFocus();
        });
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // Do not let the key-up that ends the capture press activate a button.
        if (captureAwaitingUp) {
            if (event.getKeyCode() == capturedKeyAwaitingUp) {
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    captureAwaitingUp = false;
                    capturedKeyAwaitingUp = 0;
                    KeyCaptureState.setCaptureArmed(false);
                }
                return true;
            }
            captureAwaitingUp = false;
            capturedKeyAwaitingUp = 0;
            KeyCaptureState.setCaptureArmed(false);
        }
        if (captureArmed) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                finishCapture(event);
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void askPermissions() {
        if (Helper.isOverlayDisabled(this)) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
                        ACTION_MANAGE_OVERLAY_PERMISSION_REQUEST_CODE);
            } catch (Exception unused) {
                Toast.makeText(this, "Overlay Permission Handler not Found", Toast.LENGTH_SHORT).show();
            }
        }
        if (!Helper.isOverlayDisabled(this) && Helper.isAccessibilityDisabled(this)) {
            checkAccPerms();
        }
    }

    private void checkAccPerms() {
        if (Helper.isAccessibilityDisabled(this))
            try {
                startActivityForResult(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                        ACTION_ACCESSIBILITY_PERMISSION_REQUEST_CODE);
            } catch (Exception exception) {
                Toast.makeText(this, "Acessibility Handler not Found", Toast.LENGTH_SHORT).show();
            }
    }

    public void populateText() {
        boolean overlayOk = !Helper.isOverlayDisabled(this);
        boolean accOk = !Helper.isAccessibilityDisabled(this);
        if (overlayOk && accOk) {
            tv_status_summary.setText("Ready");
            gui_setup_perm.setVisibility(View.GONE);
            // If D-pad focus was sitting on the setup action when it
            // disappeared, hand it to the cursor selector instead of leaving
            // focus on a gone view.
            if (getCurrentFocus() == gui_setup_perm && cursor_selector != null) {
                cursor_selector.post(() -> {
                    if (cursor_selector.isShown()) cursor_selector.requestFocus();
                });
            }
            return;
        }
        StringBuilder missing = new StringBuilder("Setup needed: ");
        boolean first = true;
        if (!overlayOk) {
            missing.append("overlay");
            first = false;
        }
        if (!accOk) {
            if (!first) missing.append(", ");
            missing.append("accessibility");
        }
        tv_status_summary.setText(missing.toString());
        gui_setup_perm.setVisibility(View.VISIBLE);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == ACTION_MANAGE_OVERLAY_PERMISSION_REQUEST_CODE)
            if (Helper.isOverlayDisabled(this)) {
                Toast.makeText(this, "Overlay Permissions Denied", Toast.LENGTH_SHORT).show();
            } else checkAccPerms();
        if (requestCode == ACTION_ACCESSIBILITY_PERMISSION_REQUEST_CODE)
            if (Helper.isAccessibilityDisabled(this)) {
                Toast.makeText(this, "Accessibility Services not running", Toast.LENGTH_SHORT).show();
            }
    }

    @Override
    protected void onResume() {
        super.onResume();
        //Checking services status
        checkServiceStatus();
        if (cursor_preview != null) cursor_preview.setPreviewActive(true);
        cursor_selector.post(this::tryInitialFocus);

    }

    @Override
    protected void onPause() {
        if (cursor_preview != null) cursor_preview.setPreviewActive(false);
        stopCaptureTimeout();
        boolean wasCapturing = captureArmed || captureAwaitingUp;
        captureArmed = false;
        captureAwaitingUp = false;
        capturedKeyAwaitingUp = 0;
        KeyCaptureState.setCaptureArmed(false);
        if (wasCapturing) {
            if (bt_capture != null) bt_capture.setText("Capture key");
            updateCaptureStatus();
        }
        if (repopulate != null) {
            repopulate.cancel();
            repopulate = null;
        }
        super.onPause();
    }

    /** Success-gated fixed-start focus: first winner sticks, rest no-op. */
    private void tryInitialFocus() {
        if (!freshStart || initialFocusDone) {
            return;
        }
        if (gui_setup_perm.getVisibility() == View.VISIBLE) {
            return;
        }
        android.view.View current = getCurrentFocus();
        if (current == cursor_selector) {
            initialFocusDone = true;
            return;
        }
        // The ScrollView itself can hold "focus" without showing any focus
        // target; treat that like no focus. Keys cannot have moved focus yet
        // at these call sites (pre-window-focus posts and focus gain), so
        // this never yanks focus away from a user-selected control.
        if ((current == null || current instanceof android.widget.ScrollView)
                && cursor_selector != null && cursor_selector.isShown()
                && cursor_selector.requestFocus()) {
            initialFocusDone = true;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            tryInitialFocus();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        View focused = getCurrentFocus();
        if (focused != null && focused.getId() != View.NO_ID) {
            outState.putInt(STATE_FOCUS_ID, focused.getId());
        }
        outState.putBoolean(STATE_CAPTURE_ARMED, captureArmed);
        outState.putBoolean(STATE_PREVIEW_ROLE, previewScrollRole);
    }

    private void checkServiceStatus() {
        if (repopulate != null) {
            repopulate.cancel();
        }
        //checking for changed every 2 sec
        repopulate = new CountDownTimer(2000, 2000) {
            @Override
            public void onTick(long l) { }
            @Override
            public void onFinish() {
                populateText();
                if (!isFinishing()) {
                    repopulate.start(); //restarting the timer
                }
            }
        };
        repopulate.start();
    }
}
