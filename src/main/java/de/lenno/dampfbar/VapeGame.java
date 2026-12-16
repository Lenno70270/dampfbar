package de.lenno.dampfbar;

/**
 * The vape's reaction game: while drawing, a marker runs up and down a bar; where it is when
 * the key is let go decides what comes out. The fields sit somewhere else on the bar every draw, the
 * rarest smallest and in their middle: jellyfish 5 %, rings 10 %, ghost 20 %, the rest (65 %) is
 * a plain cloud.
 */
public final class VapeGame {

    /** Half-widths of the fields around the centre (0.5) of the bar. */
    public static final float JELLY = 0.025f, RINGS = 0.075f, GHOST = 0.175f;
    /** Time from one end of the bar to the other at the start, and at the fastest. */
    private static final float SWEEP_MS = 900f, SWEEP_MIN_MS = 240f, RAMP_MS = 4000f;
    /** Where the middle of the fields is this round (0 top .. 1 bottom); moves every draw. */
    public static float center = 0.5f;
    private static final java.util.Random RNG = new java.util.Random();
    /** Drawing shorter than this gives a plain cloud whatever the marker says. */
    public static final long MIN_DRAW_MS = 500;

    /** What came out last, and when (for the little flash on the bar). */
    public static int lastResult = -1;
    public static long lastResultAt;
    /** Where the marker stood when let go, and whether the draw was too short to count. */
    public static float lastPos;
    public static boolean lastShort;

    private VapeGame() {
    }

    /**
     * Where the marker is (0 top .. 1 bottom), {@code t} ms after the draw started. It runs
     * back and forth and gets faster and faster the longer one draws: from SWEEP_MS for one
     * length of the bar at the start down to SWEEP_MIN_MS after RAMP_MS.
     */
    public static float marker(long t) {
        if (t <= 0) return 0f;
        // lengths of the bar run so far = integral of 1 / sweep(t), sweep falling linearly
        double x;
        double d = SWEEP_MIN_MS - SWEEP_MS;
        if (t <= RAMP_MS) {
            x = RAMP_MS / d * Math.log((SWEEP_MS + d * t / RAMP_MS) / SWEEP_MS);
        } else {
            x = RAMP_MS / d * Math.log(SWEEP_MIN_MS / SWEEP_MS) + (t - RAMP_MS) / SWEEP_MIN_MS;
        }
        float f = (float) (x - Math.floor(x / 2) * 2); // 0..2
        return f <= 1f ? f : 2f - f;
    }

    /** A new draw: the fields move to another spot on the bar. */
    public static void newRound() {
        float margin = GHOST + 0.03f;
        center = margin + RNG.nextFloat() * (1f - 2 * margin);
    }

    /** The field under the marker. */
    public static int fieldAt(float pos) {
        float d = Math.abs(pos - center);
        if (d < JELLY) return SmokeState.TRICK_JELLY;
        if (d < RINGS) return SmokeState.TRICK_RINGS;
        if (d < GHOST) return SmokeState.TRICK_GHOST;
        return 0;
    }

    /** Let go after drawing for {@code t} ms. */
    public static int release(long t, long now) {
        lastPos = marker(t);
        lastShort = t < MIN_DRAW_MS;
        int r = lastShort ? 0 : fieldAt(lastPos);
        lastResult = r;
        lastResultAt = now;
        return r;
    }
}
