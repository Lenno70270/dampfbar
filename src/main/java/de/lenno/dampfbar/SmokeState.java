package de.lenno.dampfbar;

import java.util.concurrent.ThreadLocalRandom;

/**
 * What one player is smoking and where in the motion they are. Times are this computer's
 * System.currentTimeMillis(); for other players they are set when their message arrives.
 * Everything the animations need is worked out from these few numbers by {@link #pose(long)}.
 */
public final class SmokeState {

    public static final int OUT_MS = 650;
    /** Part of OUT_MS after which the stub has left the fingers. */
    public static final float FLICK_AT = 0.42f;
    private static final int RAISE_MS = 260;
    private static final int LOWER_MS = 320;

    /** Lit right now, or null. */
    public Smokable item;
    /** When the lighting started. */
    public long since;
    public boolean drawing;
    /** When drawing last started or stopped. */
    public long drawChange;
    /** Seconds the last draw lasted (decides how big the cloud is). */
    public float lastDraw;
    /** Being put out: the item still shows while the hand flicks it away. */
    public Smokable outItem;
    public long outAt;

    // One-shot effects already fired for the current lighting.
    boolean flicked, puffed, restruck;
    /** Sitting with the hookah: which way they face (set once when they sit down). */
    public boolean anchored;
    public float anchorYaw;
    /** How far down sitting goes, in blocks. */
    public static final float SIT_DROP = 0.6f;
    private static final int SIT_MS = 700;
    /** Vape tricks instead of a plain cloud: 0 none, 1 rings, 2 jellyfish; running since trickAt. */
    public static final int TRICK_RINGS = 1, TRICK_JELLY = 2, TRICK_GHOST = 3;
    public int trick;
    long trickAt;
    int trickStep, trickCount, trickGroup;
    /** Jellyfish: where it started and which way it goes (fixed when it starts). */
    net.minecraft.world.phys.Vec3 trickFrom, trickDir;
    /** AFK pose: after this long without doing anything the cigarette goes into the mouth corner. */
    public static final long AFK_MS = 60_000, CORNER_MS = 700;
    /** Last time the player did something (moved, looked round, drew, swung). */
    public long lastActive;
    public boolean afk;
    long afkChange;
    double lastX, lastY, lastZ;
    float lastYaw, lastPitch;

    /** 0 normal .. 1 in the corner of the mouth (eases over CORNER_MS). */
    public float corner(long now) {
        if (afkChange == 0) return 0f;
        float t = ramp(now - afkChange, 0, CORNER_MS);
        return afk ? t : 1f - t;
    }

    void setAfk(boolean a, long now) {
        if (a == afk) return;
        float c = corner(now);
        afk = a;
        // start from where it is now, so turning round halfway does not jump
        float done = a ? c : 1f - c;
        afkChange = now - (long) (done * CORNER_MS);
    }

    /** Disposable vape: how long it has been drawn on; empty after VAPE_MS. */
    public static final long VAPE_MS = 45_000;
    public long vapeUsedMs;
    boolean emptyTold;
    /** Passed on by hand instead of flicked away (no stub), and when we took one over. */
    public boolean gave;
    public long takenAt;
    /** Sharing someone else's hookah (their second hose), or null. */
    public java.util.UUID shareWith;
    /** Vape liquid (index into Config.Liquid): tints the cloud a little. */
    public int liquid;
    /** The lighter did not catch the first time: lighting takes MISFIRE_MS longer. */
    public boolean misfire;
    public static final long MISFIRE_MS = 650, STRIKE_MS = 800;
    /** Nicotine stage (Nicotine.NONE..SHOCK) and since when; coughing. */
    public int nicStage;
    public long nicSince;
    private int nicPrev;
    long nextCough, coughAt;
    int coughs;

    public void setNic(int stage, long since) {
        if (stage == nicStage) return;
        nicPrev = nicStage;
        nicStage = stage;
        nicSince = since;
        coughs = 0;
    }

    /** Holding the head and swaying: 0..1 (in at the shock, out when it is over). */
    public float dizzy(long now) {
        if (nicStage == Nicotine.SHOCK) return ramp(now - nicSince, 0, 700);
        if (nicPrev == Nicotine.SHOCK) return 1f - ramp(now - nicSince, 0, 900);
        return 0f;
    }

    /** How long the lighting takes this time. */
    public int lightMs() {
        return item == null ? 0 : item.lightMs + (misfire ? (int) MISFIRE_MS : 0);
    }

    /** Time into the lighting with the failed strike cut out (the motion waits for the second one). */
    public long lightT(long now) {
        long t = now - since;
        if (!misfire || t < STRIKE_MS) return t;
        return t < STRIKE_MS + MISFIRE_MS ? STRIKE_MS : t - MISFIRE_MS;
    }

    /** What is left of the vape, 1 full .. 0 empty. */
    public float charge() {
        return Math.max(0f, 1f - vapeUsedMs / (float) VAPE_MS);
    }

    public boolean vapeEmpty() {
        return item == Smokable.VAPE && vapeUsedMs >= VAPE_MS;
    }

    /** Hand it over: gone from our hand without a stub flying. */
    public void giveAway(long now) {
        putOut(now);
        gave = true;
        stubThrown = true;
    }

    /** Taken over from someone else: already lit, burnt as far as theirs. */
    public void receive(Smokable s, float burnt, long now) {
        lightAged(s, now - s.lightMs - 1, now, 0xFFFFFFFF);
        misfire = false;
        burn = Math.max(0f, Math.min(1f, burnt));
        takenAt = now;
    }

    /** Burnt down: 0 fresh .. 1 only the stub is left (cigarette and cigar). */
    public float burn;
    /** Colour of this disposable vape, packed as an ARGB tint. */
    public int vapeColor;
    long burnAt;
    boolean spentTold, stubThrown;
    /** Breathing out from..until; strength 0..1. */
    long exhaleFrom;
    long exhaleUntil;
    float exhaleStrength;

    public boolean active() {
        return item != null;
    }

    public boolean lighting(long now) {
        return item != null && now - since < lightMs();
    }

    public void light(Smokable s, long now) {
        light(s, now, randomVapeColor());
    }

    public void light(Smokable s, long now, int color) {
        item = s;
        since = now;
        drawing = false;
        drawChange = 0;
        outItem = null;
        flicked = false;
        puffed = false;
        restruck = false;
        trick = 0;
        burn = 0;
        vapeUsedMs = 0;
        emptyTold = false;
        gave = false;
        takenAt = 0;
        shareWith = null;
        misfire = false;
        lastActive = now;
        afk = false;
        afkChange = 0;
        vapeColor = s == Smokable.VAPE ? color : 0xFFFFFFFF;
        burnAt = now;
        spentTold = false;
        stubThrown = false;
    }

    /** Disposable vape colours, all neon; each with a second neon for the bottom cap. */
    public static final int[] VAPE_COLORS = {0xFF39FF14, 0xFF00E5FF, 0xFFFF1493, 0xFFFF00FF, 0xFF1F51FF,
            0xFFFFF01F, 0xFFFF5F1F, 0xFFBC13FE, 0xFF00FFA3, 0xFFFF3131};
    private static final int[] VAPE_CAPS = {0xFF00E5FF, 0xFFFF00FF, 0xFFFFF01F, 0xFF00E5FF, 0xFFFF1493,
            0xFFFF1493, 0xFFFF00FF, 0xFF39FF14, 0xFF1F51FF, 0xFFFFF01F};

    public static int vapeCap(int color) {
        for (int i = 0; i < VAPE_COLORS.length; i++) if (VAPE_COLORS[i] == color) return VAPE_CAPS[i];
        return color;
    }

    /** Which ape is printed on this vape (each colour has its own). */
    public static int apeVariant(int color) {
        for (int i = 0; i < VAPE_COLORS.length; i++) if (VAPE_COLORS[i] == color) return i % 4;
        return 0;
    }

    /** The ape's shirt: a dark shade of the vape's colour. */
    public static int apeShirt(int color) {
        int r = (color >> 16 & 0xFF) * 2 / 5, g = (color >> 8 & 0xFF) * 2 / 5, b = (color & 0xFF) * 2 / 5;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int lastVapeColor;

    private static int randomVapeColor() {
        int c;
        do {
            c = VAPE_COLORS[ThreadLocalRandom.current().nextInt(VAPE_COLORS.length)];
        } while (c == lastVapeColor);
        lastVapeColor = c;
        return c;
    }

    /** Nothing left to smoke: only flicking it away remains. */
    public boolean spent() {
        return item != null && item.burnMs() > 0 && burn >= 1f;
    }

    /** It burns down by itself, and much faster while drawing. */
    void burnTick(long now) {
        long dt = Math.max(0, Math.min(1000, now - burnAt));
        burnAt = now;
        if (item == Smokable.VAPE && drawing && !lighting(now)) vapeUsedMs += dt;
        if (item == null || item.burnMs() == 0 || lighting(now)) return;
        burn = Math.min(1f, burn + dt / (float) (drawing ? item.drawBurnMs() : item.burnMs()));
    }

    /** Lit some time ago (someone we only just met): skip the lighting effects already over. */
    public void lightAged(Smokable s, long since, long now) {
        lightAged(s, since, now, randomVapeColor());
    }

    public void lightAged(Smokable s, long since, long now, int color) {
        light(s, since, color);
        burnAt = now;
        if (now - since > lightMs()) {
            flicked = true;
            puffed = true;
            restruck = true;
        }
    }

    public void putOut(long now) {
        if (item == null) return;
        outItem = item;
        outAt = now;
        gave = false;
        item = null;
        drawing = false;
        trick = 0;
        stubThrown = false;
    }

    public void setDrawing(boolean d, long now) {
        if (d == drawing) return;
        if (!d) lastDraw = (now - drawChange) / 1000f;
        drawing = d;
        drawChange = now;
    }

    /** Everything an animation frame needs. */
    public record Pose(Smokable item, float offRaise, float mainRaise, boolean lighter, float flame,
                       float ember, float flick, float sit, float burn, int vapeColor, float corner,
                       float reach, float charge, float dizzy) {
        public static final Pose NONE = new Pose(null, 0, 0, false, 0, 0, 0, 0, 0, 0xFFFFFFFF, 0, 0, 1, 0);

        public boolean visible() {
            return item != null || lighter || flick > 0 || sit > 0 || reach > 0 || dizzy > 0;
        }
    }

    /** 0 standing .. 1 sitting cross-legged (with the hookah: down when lit, up when put out). */
    public float sit(long now) {
        if (item == Smokable.SHISHA) return ramp(now - since, 0, SIT_MS);
        if (outItem == Smokable.SHISHA && now - outAt < OUT_MS) return 1f - ramp(now - outAt, 0, OUT_MS);
        return 0f;
    }

    public Pose pose(long now) {
        if (item == null) {
            if (outItem != null && now - outAt < OUT_MS) {
                float t = (now - outAt) / (float) OUT_MS;
                if (gave) {
                    // Handed over: the arm goes out to the other one and comes back empty.
                    return new Pose(t < 0.5f ? outItem : null, 0, 0, false, 0, outItem.tip ? 0.5f : 0, 0, sit(now), burn, vapeColor, 0,
                            wave(t, 0, 0.4f, 1f), charge(), dizzy(now));
                }
                // Quick raise of the wrist, then the hand drops and the stub is gone.
                return new Pose(t < FLICK_AT ? outItem : null, 0, 0, false, 0, outItem.tip ? 0.5f * (1 - t) : 0, wave(t, 0, 0.35f, 0.7f), sit(now), burn, vapeColor, 0, 0, charge(), dizzy(now));
            }
            float d = dizzy(now);
            return d > 0 ? new Pose(null, 0, 0, false, 0, 0, 0, 0, 0, 0xFFFFFFFF, 0, 0, 1, d) : Pose.NONE;
        }
        long real = now - since;
        long t = lightT(now);
        float off, main = 0, flame = 0, ember;
        boolean showLighter = false;
        if (real < lightMs()) {
            if (item.lighter) {
                off = ramp(t, 0, 450) - ramp(t, 1750, 2250);
                main = ramp(t, 250, 700) - ramp(t, 1600, 2000);
                showLighter = main > 0.01f;
                flame = t >= STRIKE_MS && t < 1600 ? 1f : 0f;
                if (misfire && real < STRIKE_MS + MISFIRE_MS) {
                    // First strike: only a spark, no flame.
                    flame = real >= STRIKE_MS && real < STRIKE_MS + 130 ? 0.5f : 0f;
                }
                ember = ramp(t, 1050, 1400) * (1f - 0.6f * ramp(t, 1700, 2100));
            } else {
                off = ramp(t, 0, 400) - ramp(t, 1050, 1450);
                ember = ramp(t, 400, 700) * (1f - 0.6f * ramp(t, 1000, 1300));
            }
        } else {
            // Steady: arm down unless drawing.
            float r;
            if (drawing) {
                r = ease(Math.min(1f, (now - drawChange) / (float) RAISE_MS));
            } else if (drawChange > 0) {
                r = 1f - ease(Math.min(1f, (now - drawChange) / (float) LOWER_MS));
            } else {
                r = 0f;
            }
            // In the corner of the mouth it stays there: drawing needs no hand.
            // AFK: the hand puts it into the corner of the mouth (or takes it back) and drops.
            float c = corner(now);
            long since = now - afkChange;
            float bump = afkChange > 0 && since < CORNER_MS ? (float) Math.sin(Math.PI * since / CORNER_MS) : 0f;
            off = Math.max(r * (1f - c), bump * 0.9f);
            ember = drawing ? 0.4f + 0.6f * ramp(now - drawChange, 150, 600) : 0.4f;
        }
        return new Pose(item, clamp(off), clamp(main), showLighter, flame, clamp(ember), 0, sit(now), burn, vapeColor, real < lightMs() ? 0f : corner(now),
                takenAt > 0 ? 1f - ramp(now - takenAt, 80, 650) : 0f, charge(), dizzy(now));
    }

    static float ramp(long t, long from, long to) {
        if (t <= from) return 0f;
        if (t >= to) return 1f;
        return ease((t - from) / (float) (to - from));
    }

    static float wave(float t, float a, float peak, float b) {
        if (t <= a || t >= b) return 0f;
        return t < peak ? ease((t - a) / (peak - a)) : 1f - ease((t - peak) / (b - peak));
    }

    static float ease(float x) {
        x = clamp(x);
        return x * x * (3f - 2f * x);
    }

    static float clamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
