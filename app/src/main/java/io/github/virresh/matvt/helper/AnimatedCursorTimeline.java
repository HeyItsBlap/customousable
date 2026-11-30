package io.github.virresh.matvt.helper;

/**
 * Frame scheduling math for the offline-converted animated cursors.
 *
 * <p>A timeline is an ordered list of steps. Each step shows one frame index
 * for a fixed duration in milliseconds and the animation loops over the
 * steps forever. All arithmetic is on plain longs/ints so the frame cycle,
 * durations and wrap-around stay unit-testable on the host JVM; the view
 * layer only asks "which frame at elapsed T" and "how long until the next
 * step" and never allocates per frame.</p>
 */
public final class AnimatedCursorTimeline {

    private final int[] stepFrames;
    private final long[] stepDurationsMs;
    private final long cycleMs;

    /**
     * @param stepFrames     frame index shown by each step; length N.
     * @param stepDurationsMs per-step duration in ms; same length N, each &gt; 0.
     * @throws IllegalArgumentException on null, empty, mismatched or
     *                                  non-positive input.
     */
    public AnimatedCursorTimeline(int[] stepFrames, long[] stepDurationsMs) {
        if (stepFrames == null || stepDurationsMs == null) {
            throw new IllegalArgumentException("steps must not be null");
        }
        if (stepFrames.length == 0) {
            throw new IllegalArgumentException("steps must not be empty");
        }
        if (stepFrames.length != stepDurationsMs.length) {
            throw new IllegalArgumentException("frames/durations length mismatch");
        }
        long total = 0L;
        for (int i = 0; i < stepDurationsMs.length; i++) {
            if (stepFrames[i] < 0) {
                throw new IllegalArgumentException("negative frame index at " + i);
            }
            if (stepDurationsMs[i] <= 0) {
                throw new IllegalArgumentException("non-positive duration at " + i);
            }
            total += stepDurationsMs[i];
        }
        this.stepFrames = stepFrames.clone();
        this.stepDurationsMs = stepDurationsMs.clone();
        this.cycleMs = total;
    }

    /** Number of steps in one loop. */
    public int stepCount() {
        return stepFrames.length;
    }

    /** Total loop duration in milliseconds. */
    public long cycleMs() {
        return cycleMs;
    }

    /** Step active at elapsed time T (loops forever; negative T clamps to 0). */
    public int stepIndexAt(long elapsedMs) {
        long t = elapsedMs < 0 ? 0 : elapsedMs % cycleMs;
        for (int i = 0; i < stepDurationsMs.length; i++) {
            if (t < stepDurationsMs[i]) {
                return i;
            }
            t -= stepDurationsMs[i];
        }
        return stepDurationsMs.length - 1;
    }

    /** Frame shown at elapsed time T. */
    public int frameAt(long elapsedMs) {
        return stepFrames[stepIndexAt(elapsedMs)];
    }

    /**
     * Milliseconds from T until the active step ends. The view uses this as
     * the next-frame delay so wakeups track authored durations exactly.
     */
    public long delayToNextStepMs(long elapsedMs) {
        long t = elapsedMs < 0 ? 0 : elapsedMs % cycleMs;
        for (int i = 0; i < stepDurationsMs.length; i++) {
            if (t < stepDurationsMs[i]) {
                return stepDurationsMs[i] - t;
            }
            t -= stepDurationsMs[i];
        }
        return stepDurationsMs[stepDurationsMs.length - 1];
    }
}
