package io.github.virresh.matvt.gui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.virresh.matvt.helper.AnimatedCursorTimeline;
import io.github.virresh.matvt.view.AnimatedCursorPacks;

/**
 * Fixed-canvas cursor preview for the settings carousel.
 *
 * <p>Shows either a static drawable or one animated pack role. Frames decode
 * once on a worker thread (never the UI thread, never per frame) and draw
 * through a reused rect/paint. Playback runs only while the activity has
 * marked previews active, the view is visible and attached; pause, hide,
 * detach or scrolling off-screen stops the callback instead of leaking it.
 * All artwork is centered in the same box, so switching choices never moves
 * the layout; pixel-art draws at an integer 2x scale without filtering.</p>
 */
public class CursorPreviewView extends View {

    private static final String LOG_TAG = "MATVT_PREVIEW";
    private static final int INTRINSIC_PX = 32;
    /** Integer upscale for crisp 32px art. */
    private static final int PREVIEW_SCALE = 2;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Paint mPaint = new Paint();
    private final RectF mDst = new RectF();
    private final List<Bitmap> mFrames = new ArrayList<>();

    /**
     * Decoded animated frames per pack/role ("kirby/n", "star/s", ...).
     * Toggling the Normal/Scroll preview reuses the cached bitmaps instead of
     * re-decoding; entries are small 32px bitmaps shared by reference (never
     * recycled, so sharing is safe) and guarded by their own lock because
     * binds decode on a worker thread.
     */
    private static final Map<String, List<Bitmap>> sRoleCache = new HashMap<>();

    private AnimatedCursorTimeline mTimeline;
    private long mBaseUptimeMs;
    private int mDecodeToken;
    private boolean mPreviewActive;
    private boolean mSmoothScale;

    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            if (!shouldPlay()) {
                return;
            }
            postInvalidate();
            long elapsed = SystemClock.uptimeMillis() - mBaseUptimeMs;
            mHandler.postDelayed(this, mTimeline.delayToNextStepMs(elapsed));
        }
    };

    public CursorPreviewView(Context context) {
        super(context);
        init();
    }

    public CursorPreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        mPaint.setAlpha(255);
        mPaint.setFilterBitmap(false);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * Bind a static drawable. Any in-flight animation stops; cached frames are
     * dropped (GC-managed, 32px each).
     *
     * @param smooth true for the two large smooth pointers (filtered scale),
     *               false for pixel-art (integer 2x, crisp).
     */
    public void bindStatic(int drawableRes, boolean smooth) {
        final int token = ++mDecodeToken;
        mHandler.removeCallbacks(mTick);
        mFrames.clear();
        mTimeline = null;
        new Thread(() -> {
            Bitmap decoded = null;
            try {
                decoded = BitmapFactory.decodeResource(getResources(), drawableRes);
            } catch (Exception e) {
                Log.w(LOG_TAG, "Preview decode failed: " + drawableRes, e);
            }
            final Bitmap frame = decoded;
            mHandler.post(() -> {
                if (token != mDecodeToken) {
                    return;
                }
                mFrames.clear();
                if (frame != null) {
                    mFrames.add(frame);
                    mPaint.setFilterBitmap(smooth);
                }
                postInvalidate();
            });
        }).start();
    }

    /**
     * Bind one animated pack role. Frames decode once per pack/role on a
     * worker thread and are then cached; playback follows the authored step
     * delays. A newer bind cancels an in-flight decode via the token, so
     * rapid Normal/Scroll toggles never leak callbacks or mix timelines.
     */
    public void bindAnimated(String pack, boolean scrollMode) {
        final String cacheKey = pack + (scrollMode ? "/s" : "/n");
        final List<Bitmap> cached;
        synchronized (sRoleCache) {
            List<Bitmap> hit = sRoleCache.get(cacheKey);
            cached = hit == null ? null : new ArrayList<>(hit);
        }
        final int token = ++mDecodeToken;
        mHandler.removeCallbacks(mTick);
        mFrames.clear();
        mTimeline = null;
        if (cached != null) {
            // Cache hit still re-resolves the timeline on the worker thread so
            // the bind path (and its hotspot/timeline switch) stays identical.
            new Thread(() -> {
                AnimatedCursorPacks.Role role = AnimatedCursorPacks.forPackRole(pack, scrollMode);
                final AnimatedCursorTimeline timeline =
                        role == null ? null : role.timeline;
                final boolean smooth = role != null && role.smoothScale;
                mHandler.post(() -> {
                    if (token != mDecodeToken) {
                        return;
                    }
                    mFrames.clear();
                    mFrames.addAll(cached);
                    mTimeline = timeline;
                    mSmoothScale = smooth;
                    mPaint.setFilterBitmap(smooth);
                    mBaseUptimeMs = SystemClock.uptimeMillis();
                    restart();
                    postInvalidate();
                });
            }).start();
            return;
        }
        new Thread(() -> {
            AnimatedCursorPacks.Role role = AnimatedCursorPacks.forPackRole(pack, scrollMode);
            List<Bitmap> decoded = new ArrayList<>();
            boolean smooth = false;
            if (role != null) {
                smooth = role.smoothScale;
                for (int resId : role.frames) {
                    Bitmap frame = null;
                    try {
                        frame = BitmapFactory.decodeResource(getResources(), resId);
                    } catch (Exception e) {
                        Log.w(LOG_TAG, "Preview frame decode failed: " + resId, e);
                    }
                    if (frame == null || frame.getWidth() != INTRINSIC_PX
                            || frame.getHeight() != INTRINSIC_PX) {
                        decoded.clear();
                        break;
                    }
                    decoded.add(frame);
                }
            }
            final List<Bitmap> frames = decoded;
            final boolean smoothFinal = smooth;
            final AnimatedCursorTimeline timeline =
                    (role != null && !frames.isEmpty()) ? role.timeline : null;
            if (!frames.isEmpty()) {
                synchronized (sRoleCache) {
                    sRoleCache.put(cacheKey, new ArrayList<>(frames));
                }
            }
            mHandler.post(() -> {
                if (token != mDecodeToken) {
                    return;
                }
                mFrames.clear();
                mFrames.addAll(frames);
                mTimeline = timeline;
                mSmoothScale = smoothFinal;
                mPaint.setFilterBitmap(smoothFinal);
                mBaseUptimeMs = SystemClock.uptimeMillis();
                restart();
                postInvalidate();
            });
        }).start();
    }

    /** Activity resume/pause hook; stopping drops the callback immediately. */
    public void setPreviewActive(boolean active) {
        mPreviewActive = active;
        if (active) {
            mBaseUptimeMs = SystemClock.uptimeMillis();
            restart();
        } else {
            mHandler.removeCallbacks(mTick);
        }
        postInvalidate();
    }

    private boolean shouldPlay() {
        return mPreviewActive && mTimeline != null && mFrames.size() > 1
                && isAttachedToWindow() && getVisibility() == VISIBLE
                && getWindowVisibility() == VISIBLE;
    }

    private void restart() {
        mHandler.removeCallbacks(mTick);
        if (shouldPlay()) {
            mHandler.post(mTick);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        restart();
    }

    @Override
    protected void onDetachedFromWindow() {
        mDecodeToken++;
        mHandler.removeCallbacks(mTick);
        mFrames.clear();
        mTimeline = null;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            restart();
        } else {
            mHandler.removeCallbacks(mTick);
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            restart();
        } else {
            mHandler.removeCallbacks(mTick);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int px = (int) (INTRINSIC_PX * PREVIEW_SCALE * getResources().getDisplayMetrics().density);
        int size = resolveSize(px, widthMeasureSpec);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mFrames.isEmpty()) {
            return;
        }
        int index = 0;
        if (mTimeline != null && mFrames.size() > 1) {
            long elapsed = SystemClock.uptimeMillis() - mBaseUptimeMs;
            index = mTimeline.frameAt(elapsed);
            if (index < 0 || index >= mFrames.size()) {
                index = 0;
            }
        }
        Bitmap frame = mFrames.get(index);
        if (frame == null || frame.isRecycled()) {
            return;
        }
        float scale = mSmoothScale
                ? Math.min(getWidth(), getHeight()) / (float) INTRINSIC_PX
                : (float) PREVIEW_SCALE * getResources().getDisplayMetrics().density;
        float w = INTRINSIC_PX * scale;
        float h = INTRINSIC_PX * scale;
        float left = (getWidth() - w) / 2f;
        float top = (getHeight() - h) / 2f;
        // Reused rect/paint: no per-frame allocation.
        mDst.set(left, top, left + w, top + h);
        canvas.drawBitmap(frame, null, mDst, mPaint);
    }
}
