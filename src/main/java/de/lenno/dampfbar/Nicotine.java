package de.lenno.dampfbar;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/**
 * Nicotine: every draw fills a level that slowly drains again. Smoke too much too fast and it
 * gets to you: first a buzz (the view sways a little), then a flash (greenish edges, coughing),
 * and when it is full the shock: you hold your head, sway, cough, walk slowly and cannot draw
 * for a while.
 */
public final class Nicotine {

    public static final int NONE = 0, BUZZ = 1, FLASH = 2, SHOCK = 3;
    public static final float BUZZ_AT = 0.55f, FLASH_AT = 0.8f;
    /** How long the shock lasts, and what is left afterwards. */
    public static final long SHOCK_MS = 25_000;
    private static final float AFTER_SHOCK = 0.6f;
    /** Drains from full to empty in this long. */
    private static final float DRAIN_S = 150f;

    /** 0 .. 1 (full = shock). */
    public static float level;
    /** When the shock started (0 = none running). */
    public static long shockAt;
    private static int sentStage;
    private static long lastTick, nextCough;
    private static final RandomSource RNG = RandomSource.create();

    private Nicotine() {
    }

    /** How much one second of drawing adds. A full 4-second draw on a cigarette is about 0.07. */
    static float perSecond(Smokable it) {
        return switch (it) {
            case ZIGARETTE, PFEIFE -> 0.018f;
            case ZIGARRE -> 0.03f;
            case JOINT -> 0.014f;
            case VAPE -> 0.026f;
            case SHISHA -> 0.015f;
            case BONG -> 0.04f;
            default -> 0f;
        };
    }

    public static boolean shocked(long now) {
        return shockAt > 0 && now - shockAt < SHOCK_MS;
    }

    public static int stage(long now) {
        if (shocked(now)) return SHOCK;
        if (level >= FLASH_AT) return FLASH;
        if (level >= BUZZ_AT) return BUZZ;
        return NONE;
    }

    /** How strongly it shows right now, 0..1 (eases in and out, also at the end of the shock). */
    public static float strength(long now) {
        if (shocked(now)) {
            long t = now - shockAt;
            float in = Math.min(1f, t / 900f), out = Math.min(1f, (SHOCK_MS - t) / 3000f);
            return Math.min(in, out) * 0.4f + 0.6f * Math.min(1f, t / 300f);
        }
        if (level < BUZZ_AT) return 0f;
        if (level < FLASH_AT) return 0.25f + 0.2f * (level - BUZZ_AT) / (FLASH_AT - BUZZ_AT);
        return 0.55f + 0.15f * Math.min(1f, (level - FLASH_AT) / (1f - FLASH_AT));
    }

    public static void reset() {
        level = 0;
        shockAt = 0;
        sentStage = 0;
        lastTick = 0;
    }

    static void tick(Minecraft mc, SmokeState s, long now) {
        if (mc.player == null) return;
        long dt = lastTick == 0 ? 0 : Math.max(0, Math.min(1000, now - lastTick));
        lastTick = now;
        if (!Config.get().nicotine) {
            level = 0;
            shockAt = 0;
        } else {
            if (s.drawing && s.item != null && !s.lighting(now) && !s.vapeEmpty()) {
                level += perSecond(s.item) * dt / 1000f;
            } else {
                level -= dt / 1000f / DRAIN_S;
            }
            level = Math.clamp(level, 0f, 1f);
            if (shockAt > 0 && !shocked(now)) shockAt = 0;
            if (level >= 1f && shockAt == 0) startShock(mc, s, now);
        }
        int st = stage(now);
        if (st != sentStage) {
            if (st == FLASH && sentStage < FLASH) DampfBarClient.overlay(Component.translatable("dampfbar.nic_flash"));
            sentStage = st;
            s.setNic(st, st == SHOCK ? shockAt : now);
            Sync.nicotine(st, st == SHOCK ? now - shockAt : 0);
        }
    }

    private static void startShock(Minecraft mc, SmokeState s, long now) {
        shockAt = now;
        level = AFTER_SHOCK;
        if (s.drawing) {
            Smokers.setDrawing(mc.player, s, false, now, 0);
            Sync.draw(false, 0);
        }
        Smokers.sound(mc.player, SoundEvents.PLAYER_HURT, 0.5f, 0.6f);
        DampfBarClient.overlay(Component.translatable("dampfbar.nic_shock"));
    }

    /** Coughing now and then (for everyone in flash or shock); called per player per tick. */
    static void cough(Minecraft mc, Player p, SmokeState s, long now) {
        int st = s == Smokers.local() ? stage(now) : s.nicStage;
        if (st < FLASH) return;
        if (now < s.nextCough) return;
        s.nextCough = now + (st == SHOCK ? 1800 + RNG.nextInt(2600) : 5000 + RNG.nextInt(7000));
        if (s.coughs == 0 && now - s.nicSince < 600) return; // not right as it starts
        s.coughs++;
        Smokers.sound(p, SoundEvents.PANDA_SNEEZE, 0.35f, 0.55f + RNG.nextFloat() * 0.15f);
        s.coughAt = now;
        Smokers.exhale(s, now, 0.12f);
    }

    /** The view sways: degrees to add to yaw and pitch. */
    public static float swayYaw(long now) {
        float k = strength(now);
        return k == 0 ? 0 : (float) (Math.sin(now / 900.0) * 1.6 + Math.sin(now / 370.0) * 0.5) * k * 2.4f;
    }

    public static float swayPitch(long now) {
        float k = strength(now);
        return k == 0 ? 0 : (float) (Math.sin(now / 1150.0 + 1.3) * 1.2 + Math.cos(now / 430.0) * 0.4) * k * 1.8f;
    }
}
