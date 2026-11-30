package io.github.virresh.matvt.view;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;

import androidx.core.content.ContextCompat;

import io.github.virresh.matvt.R;
import io.github.virresh.matvt.helper.AnimatedCursorTimeline;
import io.github.virresh.matvt.helper.CursorHotspot;
import io.github.virresh.matvt.helper.CursorSizing;
import io.github.virresh.matvt.helper.Helper;

import java.util.ArrayList;
import java.util.List;

/**
 * Draw a Mouse Cursor on screen.
 *
 * <p>The selected cursor is used normally. While the engine is in scroll mode
 * the vertical-resize scroll cursor is shown instead; clearing scroll mode
 * restores the selected cursor. The preference listener makes cursor/size
 * changes visible without restarting the accessibility service.</p>
 *
 * <p>The logical pointer remains the click/scroll coordinate for every cursor.
 * Only the draw origin moves: the crosshair uses the center of its artwork and
 * the scroll icon uses its tile center; all other cursors keep the historical
 * top-left draw origin.</p>
 *
 * <p>Animated cursors (offline-converted .ani packs, see AnimatedCursorPacks)
 * decode once to intrinsic 32px bitmaps and scale at draw time through a
 * reused destination rect, so onDraw never allocates. The frame clock only
 * posts the next step while the view is visible, attached and the screen is
 * on; hiding, detaching, mouse-off teardown or screen-off drops the callback
 * without touching the CursorVisibilityController policy, and returning to a
 * visible state restarts the loop from the current wall-clock phase.</p>
 */
public class MouseCursorView extends View {
    private static final String LOG_TAG = "MATVT_CURSOR";
    private static final int DEFAULT_ALPHA = 255;
    /** Intrinsic canvas every cursor (static or animated frame) ships on. */
    private static final int INTRINSIC_PX = 32;

    private final PointF mPointerLocation;
    private final Paint mPaintBox;
    private final SharedPreferences mPreferences;
    private final SharedPreferences.OnSharedPreferenceChangeListener mPreferenceListener;

    private Bitmap mPointerBitmap;
    private int pointerDrawableReference;
    private boolean scrollCursorActive;
    private float mDrawOffsetX;
    private float mDrawOffsetY;

    // Animated-cursor state. Frames are decoded once per pack/role at their
    // intrinsic 32px size; mAnimDstRect maps them onto the selected cursor
    // size at draw time, so size changes never re-decode.
    private final Handler mAnimHandler = new Handler(Looper.getMainLooper());
    private final Paint mAnimPaint = new Paint();
    private final RectF mAnimDstRect = new RectF();
    private final List<Bitmap> mAnimFrames = new ArrayList<>();
    private AnimatedCursorTimeline mAnimTimeline;
    private float mAnimHotspotFracX;
    private float mAnimHotspotFracY;
    private boolean mAnimSmoothScale;
    private boolean mAnimationActive;
    private String mCachedAnimKey;
    private final List<Bitmap> mCachedAnimFrames = new ArrayList<>();
    private long mAnimBaseUptimeMs;
    private boolean mScreenOn = true;
    private int mAnimDrawSizePx;
    private BroadcastReceiver mScreenReceiver;

    private final Runnable mAnimTick = new Runnable() {
        @Override
        public void run() {
            if (!shouldAnimate()) {
                mAnimationActive = false;
                return;
            }
            postInvalidate();
            long elapsed = SystemClock.uptimeMillis() - mAnimBaseUptimeMs;
            mAnimHandler.postDelayed(this, mAnimTimeline.delayToNextStepMs(elapsed));
        }
    };

    public MouseCursorView(Context context) {
        super(context);
        setWillNotDraw(false);
        mPointerLocation = new PointF();
        mPaintBox = new Paint();
        mAnimPaint.setAlpha(DEFAULT_ALPHA);

        mPreferences = context.getSharedPreferences(Helper.PREFS_ID, Context.MODE_PRIVATE);
        mPreferenceListener = (sharedPreferences, key) -> {
            if (Helper.PREF_KEY_MOUSE_ICON.equals(key)
                    || Helper.PREF_KEY_MOUSE_SIZE.equals(key)) {
                updateFromPreferences();
            }
        };
        mPreferences.registerOnSharedPreferenceChangeListener(mPreferenceListener);

        updateFromPreferences();
    }

    private void setBitmap(Context context) {
        Drawable drawable = ContextCompat.getDrawable(context, pointerDrawableReference);
        if (!(drawable instanceof BitmapDrawable)) {
            Log.w(LOG_TAG, "Cursor resource is not a bitmap: " + pointerDrawableReference);
            mPointerBitmap = null;
            return;
        }
        Bitmap originalBitmap = ((BitmapDrawable) drawable).getBitmap();
        if (originalBitmap == null) {
            mPointerBitmap = null;
            return;
        }
        // Phone-release sizing: 10 px per step, 10..210 px for steps 0..20.
        int targetSize = CursorSizing.cursorSizePx(Helper.getMouseSizePref(context));
        boolean filter = pointerDrawableReference == R.drawable.pointer
                || pointerDrawableReference == R.drawable.pointer_light;
        // Keep the two original large cursors smooth, but keep the new 32x32
        // pixel-art cursors crisp when they are scaled for the overlay.
        mPointerBitmap = Bitmap.createScaledBitmap(originalBitmap, targetSize, targetSize, filter);

        CursorHotspot.Anchor anchor;
        if (pointerDrawableReference == R.drawable.cursor_crosshair) {
            anchor = CursorHotspot.Anchor.CROSSHAIR_CENTER;
        } else if (pointerDrawableReference == R.drawable.cursor_scroll_vertical) {
            anchor = CursorHotspot.Anchor.VERTICAL_RESIZE_CENTER;
        } else {
            anchor = CursorHotspot.Anchor.TOP_LEFT;
        }
        mDrawOffsetX = CursorHotspot.offsetPx(anchor, targetSize);
        mDrawOffsetY = mDrawOffsetX;
    }

    public void updateFromPreferences() {
        Context ctx = getContext();
        int selected = StaticCursors.resFor(Helper.getMouseIconPref(ctx), R.drawable.pointer);
        pointerDrawableReference = scrollCursorActive
                ? R.drawable.cursor_scroll_vertical
                : selected;
        setBitmap(ctx);
        reloadAnimation(ctx);
        postInvalidate();
    }

    /**
     * Switch between the user's selected cursor and the automatic scroll-mode
     * cursor. Safe to call repeatedly.
     */
    public void setScrollCursorActive(boolean active) {
        if (scrollCursorActive == active) {
            return;
        }
        scrollCursorActive = active;
        updateFromPreferences();
    }

    /**
     * (Re)bind the animated backend for the current mode. Decodes each
     * pack/role once per view lifetime and reuses the intrinsic 32px bitmaps
     * across mode switches and size changes. A null role or a failed decode
     * falls back to the static bitmap above.
     */
    private void reloadAnimation(Context context) {
        stopAnimation();
        mAnimFrames.clear();
        mAnimTimeline = null;
        // The animated pack follows the persisted cursor choice (Kirby/Star);
        // every other choice stays on the static path below.
        String pack = AnimatedCursorPacks.packForChoice(Helper.getMouseIconPref(context));
        AnimatedCursorPacks.Role role =
                pack == null ? null : AnimatedCursorPacks.forPackRole(pack, scrollCursorActive);
        mAnimDrawSizePx = CursorSizing.cursorSizePx(Helper.getMouseSizePref(context));
        if (role == null || role.frames.length == 0) {
            mAnimationActive = false;
            return;
        }
        String key = pack + (scrollCursorActive ? "/s" : "/n");
        if (!key.equals(mCachedAnimKey) || mCachedAnimFrames.isEmpty()) {
            mCachedAnimFrames.clear();
            mCachedAnimKey = null;
            boolean ok = true;
            for (int resId : role.frames) {
                Bitmap frame = BitmapFactory.decodeResource(getResources(), resId);
                if (frame == null || frame.getWidth() != INTRINSIC_PX
                        || frame.getHeight() != INTRINSIC_PX) {
                    Log.w(LOG_TAG, "Animated frame missing or not 32x32: " + resId);
                    ok = false;
                    break;
                }
                mCachedAnimFrames.add(frame);
            }
            if (!ok) {
                mCachedAnimFrames.clear();
                mAnimationActive = false;
                return;
            }
            mCachedAnimKey = key;
        }
        mAnimFrames.addAll(mCachedAnimFrames);
        mAnimTimeline = role.timeline;
        mAnimHotspotFracX = role.hotspotX;
        mAnimHotspotFracY = role.hotspotY;
        mAnimSmoothScale = role.smoothScale;
        mAnimPaint.setFilterBitmap(mAnimSmoothScale);
        mAnimBaseUptimeMs = SystemClock.uptimeMillis();
        mAnimationActive = true;
        restartAnimation();
    }

    private boolean shouldAnimate() {
        return mAnimationActive && mAnimTimeline != null && !mAnimFrames.isEmpty()
                && mScreenOn && isAttachedToWindow() && getVisibility() == VISIBLE
                && getWindowVisibility() == VISIBLE;
    }

    private void restartAnimation() {
        mAnimHandler.removeCallbacks(mAnimTick);
        if (!shouldAnimate()) {
            return;
        }
        mAnimHandler.post(mAnimTick);
    }

    private void stopAnimation() {
        mAnimHandler.removeCallbacks(mAnimTick);
    }

    private void registerScreenReceiver() {
        if (mScreenReceiver != null) {
            return;
        }
        mScreenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    mScreenOn = false;
                    stopAnimation();
                    // Freeze on the current frame; no invalidation while off.
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    mScreenOn = true;
                    // Re-phase to now so the loop resumes sanely instead of
                    // jumping through the frames missed while the screen was off.
                    mAnimBaseUptimeMs = SystemClock.uptimeMillis();
                    restartAnimation();
                    postInvalidate();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        try {
            getContext().registerReceiver(mScreenReceiver, filter);
        } catch (RuntimeException e) {
            Log.w(LOG_TAG, "Screen receiver registration failed", e);
            mScreenReceiver = null;
        }
    }

    private void unregisterScreenReceiver() {
        if (mScreenReceiver != null) {
            try {
                getContext().unregisterReceiver(mScreenReceiver);
            } catch (RuntimeException e) {
                Log.w(LOG_TAG, "Screen receiver unregister failed", e);
            }
            mScreenReceiver = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        registerScreenReceiver();
        restartAnimation();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            restartAnimation();
        } else {
            stopAnimation();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            restartAnimation();
        } else {
            stopAnimation();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mAnimationActive && mAnimTimeline != null && !mAnimFrames.isEmpty()) {
            long elapsed = SystemClock.uptimeMillis() - mAnimBaseUptimeMs;
            int frameIndex = mAnimTimeline.frameAt(elapsed);
            if (frameIndex < 0 || frameIndex >= mAnimFrames.size()) {
                frameIndex = 0;
            }
            Bitmap frame = mAnimFrames.get(frameIndex);
            if (frame != null && !frame.isRecycled()) {
                float size = (float) mAnimDrawSizePx;
                float left = CursorHotspot.renderOrigin(
                        mPointerLocation.x, size * mAnimHotspotFracX);
                float top = CursorHotspot.renderOrigin(
                        mPointerLocation.y, size * mAnimHotspotFracY);
                // Reused rect/paint: no per-frame allocation.
                mAnimDstRect.set(left, top, left + size, top + size);
                canvas.drawBitmap(frame, null, mAnimDstRect, mAnimPaint);
                return;
            }
        }
        if (mPointerBitmap == null) {
            return;
        }
        mPaintBox.setAlpha(DEFAULT_ALPHA);
        canvas.drawBitmap(mPointerBitmap,
                CursorHotspot.renderOrigin(mPointerLocation.x, mDrawOffsetX),
                CursorHotspot.renderOrigin(mPointerLocation.y, mDrawOffsetY),
                mPaintBox);
    }

    public void updatePosition(PointF p) {
        mPointerLocation.x = p.x;
        mPointerLocation.y = p.y;
        this.postInvalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        unregisterScreenReceiver();
        // Cached frame bitmaps are small (32px) and GC-managed; clearing the
        // references is enough, no explicit recycle that could race a rebind.
        mAnimFrames.clear();
        mCachedAnimFrames.clear();
        mCachedAnimKey = null;
        mPreferences.unregisterOnSharedPreferenceChangeListener(mPreferenceListener);
        super.onDetachedFromWindow();
    }
}
