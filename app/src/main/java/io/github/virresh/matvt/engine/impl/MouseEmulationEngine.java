package io.github.virresh.matvt.engine.impl;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.graphics.Path;
import android.graphics.PointF;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.widget.Toast;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import io.github.virresh.matvt.view.MouseCursorView;
import io.github.virresh.matvt.view.OverlayView;

public class MouseEmulationEngine {

    private static String LOG_TAG = "MOUSE_EMULATION";

    CountDownTimer waitToChange;

    private boolean isInScrollMode = false;

    // service which started this engine
    private AccessibilityService mService;

    private final PointerControl mPointerControl;

    private int momentumStack;

    private boolean isEnabled;

    public static int bossKey;

    /** "keycode" (legacy default) or "scancode". */
    public static String bossKeyMode = KeyEventMatcher.MODE_KEYCODE;

    public static int scrollSpeed;

    public static boolean isBossKeyDisabled;

    private final Handler timerHandler;

    private Runnable previousRunnable;

    /**
     * Single owner of the 30 s idle-hide policy. Unlike the old
     * previousRunnable/disappear hand-off, this controller cannot leave an
     * orphaned timeout behind when movement keys repeat.
     */
    private final CursorVisibilityController mVisibility;

    // tells which keycodes correspond to which pointer movement in scroll and movement mode
    // scroll directions don't match keycode instruction because that's how swiping works
    private static final Map<Integer, Integer> scrollCodeMap;
    static {
        Map<Integer, Integer> integerMap = new HashMap<>();
        integerMap.put(KeyEvent.KEYCODE_DPAD_UP, PointerControl.DOWN);
        integerMap.put(KeyEvent.KEYCODE_DPAD_DOWN, PointerControl.UP);
        integerMap.put(KeyEvent.KEYCODE_DPAD_LEFT, PointerControl.RIGHT);
        integerMap.put(KeyEvent.KEYCODE_DPAD_RIGHT, PointerControl.LEFT);
        integerMap.put(KeyEvent.KEYCODE_PROG_GREEN, PointerControl.DOWN);
        integerMap.put(KeyEvent.KEYCODE_PROG_RED, PointerControl.UP);
        integerMap.put(KeyEvent.KEYCODE_PROG_BLUE, PointerControl.RIGHT);
        integerMap.put(KeyEvent.KEYCODE_PROG_YELLOW, PointerControl.LEFT);
        scrollCodeMap = Collections.unmodifiableMap(integerMap);
    }

    private static final Map<Integer, Integer> movementCodeMap;
    static {
        Map<Integer, Integer> integerMap = new HashMap<>();
        integerMap.put(KeyEvent.KEYCODE_DPAD_UP, PointerControl.UP);
        integerMap.put(KeyEvent.KEYCODE_DPAD_DOWN, PointerControl.DOWN);
        integerMap.put(KeyEvent.KEYCODE_DPAD_LEFT, PointerControl.LEFT);
        integerMap.put(KeyEvent.KEYCODE_DPAD_RIGHT, PointerControl.RIGHT);
        movementCodeMap = Collections.unmodifiableMap(integerMap);
    }

    private static final Set<Integer> actionableKeyMap;
    static {
        Set<Integer> integerSet = new HashSet<>();
        integerSet.add(KeyEvent.KEYCODE_DPAD_UP);
        integerSet.add(KeyEvent.KEYCODE_DPAD_DOWN);
        integerSet.add(KeyEvent.KEYCODE_DPAD_LEFT);
        integerSet.add(KeyEvent.KEYCODE_DPAD_RIGHT);
        integerSet.add(KeyEvent.KEYCODE_PROG_GREEN);
        integerSet.add(KeyEvent.KEYCODE_PROG_YELLOW);
        integerSet.add(KeyEvent.KEYCODE_PROG_BLUE);
        integerSet.add(KeyEvent.KEYCODE_PROG_RED);
        actionableKeyMap = Collections.unmodifiableSet(integerSet);
    }

    private static final Set<Integer> colorSet;
    static {
        Set<Integer> integerSet = new HashSet<>();
        integerSet.add(KeyEvent.KEYCODE_PROG_GREEN);
        integerSet.add(KeyEvent.KEYCODE_PROG_YELLOW);
        integerSet.add(KeyEvent.KEYCODE_PROG_BLUE);
        integerSet.add(KeyEvent.KEYCODE_PROG_RED);
        colorSet = Collections.unmodifiableSet(integerSet);
    }

    public MouseEmulationEngine (Context c, OverlayView ov) {
        momentumStack = 0;
        timerHandler = new Handler(Looper.getMainLooper());
        // overlay view for drawing mouse
        MouseCursorView mCursorView = new MouseCursorView(c);
        ov.addFullScreenLayer(mCursorView);
        mPointerControl = new PointerControl(ov, mCursorView);
        mVisibility = new CursorVisibilityController(new CursorVisibilityController.Host() {
            @Override
            public void showCursor() {
                mPointerControl.reappear();
            }

            @Override
            public void hideCursor() {
                mPointerControl.disappear();
            }

            @Override
            public void postHide(Runnable callback, long delayMs) {
                timerHandler.postDelayed(callback, delayMs);
            }

            @Override
            public void cancelHide(Runnable callback) {
                timerHandler.removeCallbacks(callback);
            }
        });
        mPointerControl.disappear();
        Log.i(LOG_TAG, "X, Y: " + mPointerControl.getPointerLocation().x + ", " + mPointerControl.getPointerLocation().y);
    }

    public void init(@NonNull AccessibilityService s) {
        this.mService = s;
        stopMotion();
        mPointerControl.reset();
        isEnabled = false;
        // A reconnect/re-init starts with mouse mode off and no delayed work.
        mVisibility.onMouseDisabled();
    }

    /**
     * Accessibility service teardown. Cancel the idle callback, any movement
     * repeat, and the boss-key countdown so no delayed work outlives the
     * overlay.
     */
    public void shutdown() {
        if (waitToChange != null) {
            waitToChange.cancel();
            waitToChange = null;
        }
        stopMotion();
        mVisibility.shutdown();
        timerHandler.removeCallbacksAndMessages(null);
        isEnabled = false;
    }

    /**
     * Stop the current repeat runnable. Every repeated movement ACTION_DOWN
     * calls this before starting a new runnable; no hide callback is involved
     * here, so nothing can be orphaned.
     */
    private void stopMotion() {
        if (previousRunnable != null) {
            timerHandler.removeCallbacks(previousRunnable);
            previousRunnable = null;
        }
        momentumStack = 0;
    }

    private void attachTimer (final int direction) {
        stopMotion();
        mVisibility.onActivity();
        previousRunnable = new Runnable() {
            @Override
            public void run() {
                mVisibility.onActivity();
                mPointerControl.move(direction, momentumStack);
                momentumStack += 1;
                timerHandler.postDelayed(this, 30);
            }
        };
        timerHandler.postDelayed(previousRunnable, 0);
    }

    /**
     * Send input via Android's gestureAPI
     * Only sends swipes
     * see {@link MouseEmulationEngine#createClick(PointF, long)} for clicking at a point
     * @param originPoint
     * @param direction
     */
    private void attachGesture (final PointF originPoint, final int direction) {
        stopMotion();
        mVisibility.onActivity();
        previousRunnable = new Runnable() {
            @Override
            public void run() {
                mVisibility.onActivity();
                mService.dispatchGesture(createSwipe(originPoint, direction, 12 + momentumStack), null, null);
                momentumStack += 1;
                timerHandler.postDelayed(this, 30);
            }
        };
        timerHandler.postDelayed(previousRunnable, 0);
    }

    private static GestureDescription createClick (PointF clickPoint, long duration) {
        final int DURATION = 1 + (int) duration;
        Log.i(LOG_TAG, "Actual Duration used -- " + DURATION);
        Path clickPath = new Path();
        clickPath.moveTo(clickPoint.x, clickPoint.y);
        GestureDescription.StrokeDescription clickStroke =
                new GestureDescription.StrokeDescription(clickPath, 0, DURATION);
        GestureDescription.Builder clickBuilder = new GestureDescription.Builder();
        clickBuilder.addStroke(clickStroke);
        return clickBuilder.build();
    }

    private static GestureDescription createSwipe (PointF originPoint, int direction, int momentum) {
        // Shipped v1.0.3 phone release used a slightly longer stroke than the
        // v1.03 TV build. Keep it so scroll gesture recognition matches the
        // version that worked on this phone.
        final int DURATION = scrollSpeed + 20;
        Path clickPath = new Path();
        PointF lineDirection = new PointF(originPoint.x + momentum * PointerControl.dirX[direction], originPoint.y + momentum * PointerControl.dirY[direction]);
        clickPath.moveTo(originPoint.x, originPoint.y);
        clickPath.lineTo(lineDirection.x, lineDirection.y);
        GestureDescription.StrokeDescription clickStroke =
                new GestureDescription.StrokeDescription(clickPath, 0, DURATION);
        GestureDescription.Builder clickBuilder = new GestureDescription.Builder();
        clickBuilder.addStroke(clickStroke);
        return clickBuilder.build();
    }

    private boolean isBossKey(KeyEvent keyEvent) {
        return KeyEventMatcher.matches(bossKeyMode, bossKey,
                keyEvent.getKeyCode(), keyEvent.getScanCode());
    }

    /**
     * The shipped v1.0.3 phone build treated DPAD_CENTER, ENTER and
     * NUMPAD_ENTER as the click key. A phone keypad may report the center
     * button as ENTER rather than DPAD_CENTER.
     */
    private static boolean isClickKeyCode(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    /**
     * Keep the scroll-mode flag, the visible cursor and the hide policy in
     * sync. Scroll mode is only meaningful while mouse mode is enabled.
     */
    private void setScrollMode(boolean enabled) {
        isInScrollMode = enabled && isEnabled;
        mPointerControl.setScrollCursor(isInScrollMode);
        mVisibility.onScrollModeChanged(isInScrollMode);
    }

    /** Turn scroll mode off without briefly enabling the overlay. */
    private void clearScrollMode() {
        isInScrollMode = false;
        mPointerControl.setScrollCursor(false);
    }

    public boolean perform (KeyEvent keyEvent) {

        // toggle mouse mode if going via bossKey
        if (isBossKey(keyEvent) && !isBossKeyDisabled) {
            if (keyEvent.getAction() == KeyEvent.ACTION_UP) {
                if (waitToChange != null) {
                    // cancel change countdown
                    waitToChange.cancel();
                    waitToChange = null;
                    if (isEnabled) return true;
                } else if (isEnabled) {
                    // Long-press countdown already made the mode decision.
                    return true;
                }
            }
            if (keyEvent.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyEvent.getRepeatCount() > 0) {
                    // A held boss key is one decision. Restarting the countdown
                    // on every repeat could toggle the mode twice.
                    return true;
                }
                waitToChange();
                if (isEnabled){
                    setScrollMode(!isInScrollMode);
                    Toast.makeText(mService, isInScrollMode ? "Scroll Mode: Enabled" : "Scroll Mode: Disabled",
                            Toast.LENGTH_SHORT).show();
                    return true;
                }
            }
        }
        else if (isBossKey(keyEvent)) {
            // bossKey is set to disabled, let system do it's thing
            return false;
        }
        // keep full functionality on full size remotes
        if (keyEvent.getAction() == KeyEvent.ACTION_DOWN
                && keyEvent.getKeyCode() == KeyEvent.KEYCODE_INFO
                && keyEvent.getRepeatCount() == 0) {
            if (this.isEnabled) {
                // mouse already enabled, disable it and make it go away
                this.isEnabled = false;
                stopMotion();
                clearScrollMode();
                mVisibility.onMouseDisabled();
                Toast.makeText(mService, "Dpad Mode", Toast.LENGTH_SHORT).show();
                return true;
            } else {
                // mouse is disabled, enable it, reset it and show it
                this.isEnabled = true;
                clearScrollMode();
                mPointerControl.reset();
                mVisibility.onMouseEnabled();
                Toast.makeText(mService, "Mouse/Scroll", Toast.LENGTH_SHORT).show();
            }
        }

        if (!isEnabled) {
            // mouse is disabled, don't do anything and let the system consume this event
            return false;
        }
        boolean consumed = false;
        if (keyEvent.getAction() == KeyEvent.ACTION_DOWN){
            if (scrollCodeMap.containsKey(keyEvent.getKeyCode())) {
                if (isInScrollMode || colorSet.contains(keyEvent.getKeyCode())) {
                    attachGesture(mPointerControl.getPointerLocation(), scrollCodeMap.get(keyEvent.getKeyCode()));
                }
                else if (movementCodeMap.containsKey(keyEvent.getKeyCode())){
                    attachTimer(movementCodeMap.get(keyEvent.getKeyCode()));
                }
                consumed = true;
            }
            else if (isClickKeyCode(keyEvent.getKeyCode())) {
                // Count the press as activity, then just consume it to prevent
                // propagation; the tap itself is dispatched on key-up.
                mVisibility.onActivity();
                consumed = true;
            }
        }
        else if (keyEvent.getAction() == KeyEvent.ACTION_UP) {
            // key released, cancel any ongoing effects and clean-up
            // since bossKey is also now a part of this stuff, consume it if events enabled
            if (actionableKeyMap.contains(keyEvent.getKeyCode())
                    || isBossKey(keyEvent)) {
                stopMotion();
                mVisibility.onActivity();
                consumed = true;
            }
            else if (isClickKeyCode(keyEvent.getKeyCode())) {
                // Shipped v1.0.3 phone behaviour: dispatch one tap at the
                // cursor and consume the key. It deliberately does not walk
                // accessibility nodes or move accessibility focus first.
                stopMotion();
                mVisibility.onActivity();
                mService.dispatchGesture(createClick(mPointerControl.getPointerLocation(),
                        keyEvent.getEventTime() - keyEvent.getDownTime()), null, null);
                consumed = true;
            }
        }
        return consumed;
    }

    private void setMouseModeEnabled(boolean enable) {
        if (enable) {
            // Enable Mouse Mode
            this.isEnabled = true;
            clearScrollMode();
            mPointerControl.reset();
            mVisibility.onMouseEnabled();
            Toast.makeText(mService, "Mouse Mode", Toast.LENGTH_SHORT).show();
        }
        else {
            // Disable Mouse Mode
            this.isEnabled = false;
            stopMotion();
            clearScrollMode();
            mVisibility.onMouseDisabled();
            Toast.makeText(mService, "D-Pad Mode", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Simple count down timer for checking keypress duration
     */
    private void waitToChange() {
        if (waitToChange != null) {
            waitToChange.cancel();
            waitToChange = null;
        }
        waitToChange = new CountDownTimer(800, 800) {
            @Override
            public void onTick(long l) { }
            @Override
            public void onFinish() {
                waitToChange = null;
                setMouseModeEnabled(!isEnabled);
            }
        };
        waitToChange.start();
    }

}
