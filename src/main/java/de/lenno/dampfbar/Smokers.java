package de.lenno.dampfbar;

import de.lenno.dampfbar.compat.Compat;
import de.lenno.dampfbar.render.Smoke;
import de.lenno.dampfbar.render.Stubs;
import de.lenno.dampfbar.render.Tips;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Every player's {@link SmokeState}, ours included, plus the smoke, flames and sounds. */
public final class Smokers {

    private static final Map<UUID, SmokeState> STATES = new HashMap<>();
    private static final SmokeState LOCAL = new SmokeState();
    private static final RandomSource RNG = RandomSource.create();

    private Smokers() {
    }

    public static SmokeState local() {
        return LOCAL;
    }

    /** State of any player (the local one too); never null. */
    public static SmokeState of(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(uuid)) return LOCAL;
        return STATES.computeIfAbsent(uuid, u -> new SmokeState());
    }

    /** Only if there is one, for the renderers (they run for every player every frame). */
    public static SmokeState peek(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(uuid)) return LOCAL;
        return STATES.get(uuid);
    }

    public static void clear() {
        STATES.clear();
        LOCAL.item = null;
        LOCAL.outItem = null;
        LOCAL.drawing = false;
    }

    public static void forget(UUID uuid) {
        STATES.remove(uuid);
    }

    // ---- the draw key --------------------------------------------------------------------------

    static void handleDrawKey(Minecraft mc) {
        if (mc.player == null) return;
        SmokeState s = LOCAL;
        long now = DampfBarClient.now();
        if (!s.active()) {
            if (s.drawing) s.setDrawing(false, now);
            return;
        }
        // Swallow the presses so the game does not swap hands.
        boolean pressed = false;
        while (mc.options.keySwapOffhand.consumeClick()) pressed = true;
        if (s.spent()) {
            // Smoked up: the key flicks the stub away.
            if (s.drawing) {
                setDrawing(mc.player, s, false, now, 0);
                Sync.draw(false, 0);
            }
            if (pressed && Compat.screen(mc) == null) DampfBarClient.choose(Smokable.AUS);
            return;
        }
        if (Nicotine.shocked(now)) {
            // Too much: no drawing until it has passed.
            if (s.drawing) {
                setDrawing(mc.player, s, false, now, 0);
                Sync.draw(false, 0);
            }
            if (pressed) {
                long left = (Nicotine.SHOCK_MS - (now - Nicotine.shockAt) + 999) / 1000;
                DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.nic_wait", left));
            }
            return;
        }
        boolean want = Compat.screen(mc) == null && mc.options.keySwapOffhand.isDown() && !s.lighting(now);
        if (want != s.drawing) {
            if (want && s.item == Smokable.VAPE) VapeGame.newRound();
            int trick = want ? 0 : rollTrick(s, now);
            setDrawing(mc.player, s, want, now, trick);
            Sync.draw(want, trick);
        }
    }

    // ---- handing it over ----------------------------------------------------------------------

    /** What can be passed round. */
    static boolean passable(Smokable it) {
        return it == Smokable.JOINT;
    }

    /** The player we look at, close enough to hand something to. */
    static Player target(Minecraft mc) {
        if (mc.crosshairPickEntity instanceof Player t && t.distanceTo(mc.player) < 3.5f) return t;
        // Not exactly on them: the nearest one more or less straight ahead.
        Vec3 eye = mc.player.getEyePosition(), look = mc.player.getLookAngle();
        Player best = null;
        double bestD = 3.5;
        for (Player o : mc.level.players()) {
            if (o == mc.player || o.isInvisible()) continue;
            Vec3 to = o.getEyePosition().subtract(eye);
            double d = to.length();
            if (d < bestD && to.normalize().dot(look) > 0.93) {
                bestD = d;
                best = o;
            }
        }
        return best;
    }

    /** The pass key: hand our joint to the player we look at. */
    public static void tryPass(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        SmokeState s = LOCAL;
        long now = DampfBarClient.now();
        if (s.item == null || !passable(s.item)) {
            DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.pass_nothing"));
            return;
        }
        if (s.lighting(now) || s.spent()) return;
        Player t = target(mc);
        if (t == null) {
            DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.pass_look"));
            return;
        }
        String name = t.getName().getString();
        if (!Sync.hasMod(t.getUUID())) {
            DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.pass_nomod", name));
            return;
        }
        SmokeState other = peek(t.getUUID());
        if (other != null && other.active()) {
            DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.pass_busy", name));
            return;
        }
        Smokable it = s.item;
        float burn = s.burn;
        if (s.drawing) {
            setDrawing(mc.player, s, false, now, 0);
            Sync.draw(false, 0);
        }
        Sync.pass(t.getUUID(), it, burn, false);
        s.giveAway(now);
        Sync.out(true);
        // Show it in their hand at once; their own message follows.
        of(t.getUUID()).receive(it, burn, now);
        sound(mc.player, SoundEvents.ITEM_PICKUP, 0.3f, 1.4f);
        DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.pass_given", it.title(), name));
    }

    /** Someone handed us something. */
    public static void received(Minecraft mc, de.lenno.dampfbar.net.Relay.Sender from, Smokable it, float burn, boolean back) {
        if (mc.player == null) return;
        SmokeState s = LOCAL;
        long now = DampfBarClient.now();
        if (s.active()) {
            // Hands full: give it back (once, so it cannot go to and fro).
            if (!back) Sync.pass(from.uuid(), it, burn, true);
            return;
        }
        s.receive(it, burn, now);
        Sync.announce(true);
        SmokeState theirs = peek(from.uuid());
        if (theirs != null && theirs.item == it) theirs.giveAway(now);
        sound(mc.player, SoundEvents.ITEM_PICKUP, 0.3f, 1.2f);
        DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable(back ? "dampfbar.pass_back" : "dampfbar.pass_got",
                it.title(), from.name(), DampfBarClient.drawKeyName()));
    }

    /** Test hook: force the next vape breath (-1 = roll as usual). */
    public static int forceTrick = -1;

    /** Vape only: the reaction game decides (see VapeGame). An empty vape does no tricks. */
    private static int rollTrick(SmokeState s, long now) {
        if (s.item != Smokable.VAPE || s.vapeEmpty()) return 0;
        int r;
        if (Config.get().vapeGame) {
            r = VapeGame.release(now - s.drawChange, now);
        } else {
            // Game switched off: the same chances, rolled.
            float x = RNG.nextFloat();
            r = now - s.drawChange < VapeGame.MIN_DRAW_MS ? 0
                    : x < 0.05f ? SmokeState.TRICK_JELLY : x < 0.15f ? SmokeState.TRICK_RINGS : x < 0.35f ? SmokeState.TRICK_GHOST : 0;
        }
        return forceTrick >= 0 ? forceTrick : r;
    }

    public static void setDrawing(Player p, SmokeState s, boolean on, long now) {
        setDrawing(p, s, on, now, 0);
    }

    /** Start or stop drawing (ours from the key, others' from their messages). */
    public static void setDrawing(Player p, SmokeState s, boolean on, long now, int trick) {
        s.setDrawing(on, now);
        if (on) {
            if (s.item.tip) sound(p, SoundEvents.FIRE_AMBIENT, 0.35f, 1.6f);
            else if (s.item == Smokable.VAPE) sound(p, SoundEvents.BEEHIVE_WORK, 0.25f, 1.8f);
            else if (s.item == Smokable.SHISHA || s.item == Smokable.BONG) sound(p, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.5f, 1.2f);
        } else {
            // The longer the draw, the more comes out; nothing more after 4 seconds.
            float strength = Math.clamp((s.lastDraw - 0.1f) / 3.9f, 0.04f, 1f);
            if (s.item == Smokable.VAPE) {
                // Running low: less and less comes out; empty, hardly a breath.
                float c = s.charge();
                if (c <= 0f) strength = 0.04f;
                else if (c < 0.25f) strength *= 0.3f + 0.7f * c / 0.25f;
            }
            if (trick != 0 && s.item == Smokable.VAPE) {
                s.trick = trick;
                s.trickAt = now;
                s.trickStep = 0;
                s.trickCount = strength > 0.5f ? 5 : 4;
            } else {
                exhale(s, now, strength);
            }
        }
    }

    static void exhale(SmokeState s, long now, float strength) {
        s.exhaleStrength = strength;
        s.exhaleFrom = now;
        s.exhaleUntil = now + 220 + Math.round(2300 * strength);
    }

    public static void onPutOut(Player p, SmokeState s) {
        if (s.outItem != null && s.outItem.tip) sound(p, SoundEvents.FIRE_EXTINGUISH, 0.3f, 1.7f);
    }

    // ---- every tick ----------------------------------------------------------------------------

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        long now = DampfBarClient.now();
        Nicotine.tick(mc, LOCAL, now);
        tickOne(mc, mc.player, LOCAL, now);
        for (Map.Entry<UUID, SmokeState> e : STATES.entrySet()) {
            Player p = level.getPlayerByUUID(e.getKey());
            if (p != null && p != mc.player) tickOne(mc, p, e.getValue(), now);
        }
    }

    /** Anything the player does counts: moving, looking round, drawing. */
    private static void afkTick(Player p, SmokeState s, long now) {
        boolean active = s.drawing
                || Math.abs(p.getX() - s.lastX) + Math.abs(p.getY() - s.lastY) + Math.abs(p.getZ() - s.lastZ) > 0.01
                || Math.abs(Mth.wrapDegrees(p.getYRot() - s.lastYaw)) > 1.5f || Math.abs(p.getXRot() - s.lastPitch) > 1.5f;
        s.lastX = p.getX();
        s.lastY = p.getY();
        s.lastZ = p.getZ();
        s.lastYaw = p.getYRot();
        s.lastPitch = p.getXRot();
        if (active || s.lastActive == 0) s.lastActive = now;
        boolean can = s.item != null && s.item.corner() && !s.lighting(now) && !s.spent();
        s.setAfk(can && !active && now - s.lastActive >= SmokeState.AFK_MS, now);
    }

    private static void tickOne(Minecraft mc, Player p, SmokeState s, long now) {
        if (s.outItem != null && now - s.outAt > SmokeState.OUT_MS) s.outItem = null;
        // Sitting down with the hookah: face the way they looked, hookah goes in front.
        if (s.sit(now) > 0) {
            if (!s.anchored) {
                s.anchored = true;
                s.anchorYaw = p.getYRot();
                // With someone else's hookah: turn to face it.
                Player host = s.shareWith == null ? null : mc.level.getPlayerByUUID(s.shareWith);
                SmokeState hs = host == null ? null : peek(host.getUUID());
                if (hs != null) {
                    Vec3 d = de.lenno.dampfbar.render.Hookahs.hookahAt(host, hs, 1f).subtract(p.position());
                    s.anchorYaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
                }
            }
        } else {
            s.anchored = false;
        }
        s.burnTick(now);
        afkTick(p, s, now);
        Nicotine.cough(mc, p, s, now);
        if (p == mc.player && s.vapeEmpty() && !s.emptyTold) {
            s.emptyTold = true;
            sound(p, SoundEvents.FIRE_EXTINGUISH, 0.25f, 1.9f);
            DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.vape_empty", DampfBarClient.menuKeyName()));
        }
        // Sitting with someone: when their hookah goes, we get up too.
        if (p == mc.player && s.item == Smokable.SHISHA && s.shareWith != null) {
            SmokeState hs = peek(s.shareWith);
            if (hs == null || hs.item != Smokable.SHISHA) {
                DampfBarClient.choose(Smokable.AUS);
                DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.share_gone"));
                return;
            }
        }
        if (p == mc.player && s.spent() && !s.spentTold) {
            s.spentTold = true;
            DampfBarClient.overlay(net.minecraft.network.chat.Component.translatable("dampfbar.spent", DampfBarClient.drawKeyName()));
        }
        // Put out: the stub leaves the fingers at the top of the flick and flies off.
        if (s.outItem != null && s.outItem.burnMs() > 0 && !s.stubThrown && now - s.outAt >= SmokeState.OUT_MS * SmokeState.FLICK_AT) {
            s.stubThrown = true;
            Vec3 from = Tips.tip(p.getId());
            if (from == null) from = hand(mc, p).add(0, 0.25, 0);
            Stubs.flick(s.outItem, s.burn, from, look(p).scale(0.3).add(0, 0.16, 0).add(p.getDeltaMovement()));
        }
        Smokable it = s.item;
        if (it == null) {
            if (s.outItem != null && s.outItem.tip && now - s.outAt < 400) {
                // A last little wisp from the stub.
                Vec3 at = Tips.tip(p.getId());
                if (RNG.nextInt(2) == 0) Smoke.wisp(at != null ? at : hand(mc, p), 0.05f, 0.3f);
            }
            if (now < s.exhaleUntil) breathe(mc, p, s, now);
            return;
        }
        long t = now - s.since;
        if (it.lighter) {
            if (!s.flicked && t >= SmokeState.STRIKE_MS) {
                s.flicked = true;
                sound(p, SoundEvents.FLINTANDSTEEL_USE, s.misfire ? 0.6f : 0.8f, 1.2f);
            }
            if (s.misfire && !s.restruck && t >= SmokeState.STRIKE_MS + SmokeState.MISFIRE_MS) {
                // The first strike did not catch: once more.
                s.restruck = true;
                sound(p, SoundEvents.FLINTANDSTEEL_USE, 0.85f, 1.1f);
            }
            t = s.lightT(now);
            if (s.flicked && t < 1600 && t > 1100 && RNG.nextInt(2) == 0) {
                // The tip catching: little puffs right at the mouth.
                puff(mc, mouth(mc, p).add(look(p).scale(0.3)), 0.12f, 0.015f, 0.35f);
            }
            if (!s.puffed && t >= 1950) {
                s.puffed = true;
                exhale(s, now, 0.22f);
            }
        } else if (!s.puffed && t >= it.lightMs - 250) {
            s.puffed = true;
            if (it == Smokable.VAPE) sound(p, SoundEvents.BEEHIVE_WORK, 0.3f, 1.8f);
            exhale(s, now, 0.25f);
        }
        if (now < s.exhaleUntil) breathe(mc, p, s, now);
        if (s.trick != 0) trick(mc, p, s, now);

        // Smoking by itself, also when just held: a thin wisp from the glowing tip, steam off
        // the vape now and then, the hookah bowl on the back.
        if (!s.lighting(now)) idleSmoke(mc, p, s, it);
        if ((it == Smokable.SHISHA || it == Smokable.BONG) && s.drawing && RNG.nextInt(4) == 0) {
            sound(p, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.25f, 1.4f + RNG.nextFloat() * 0.4f);
        }
    }

    /**
     * Blow the smoke out of the mouth, in the direction the player looks: many small puffs per
     * tick, spread into a cone, so they melt into one cloud instead of a row of balls.
     */
    private static void breathe(Minecraft mc, Player p, SmokeState s, long now) {
        Smokable it = s.item != null ? s.item : s.outItem;
        if (it == null) return;
        Vec3 look = look(p);
        Vec3 m = mouth(mc, p).add(look.scale(0.22));
        float k = Math.min(2.4f, s.exhaleStrength * it.cloud);
        // Strong at first, fading out towards the end of the breath.
        float left = (s.exhaleUntil - now) / (float) Math.max(1, s.exhaleUntil - s.exhaleFrom);
        float flow = (0.35f + 0.65f * left) * (1.2f + 3.6f * Math.min(1f, k / 1.5f) + 1.4f * Math.max(0f, k - 1.5f));
        flow *= Config.get().smokeFactor();
        int n = (int) flow + (RNG.nextFloat() < flow - (int) flow ? 1 : 0);
        Smoke.tint(it == Smokable.VAPE ? Config.Liquid.byIndex(s.liquid).rgb : 0xFFFFFF);
        float alpha = it == Smokable.VAPE || it == Smokable.SHISHA || it == Smokable.BONG ? 0.5f : 0.38f;
        for (int i = 0; i < n; i++) {
            double speed = (0.07 + 0.07 * Math.min(1.5f, k)) * (0.55 + 0.6 * RNG.nextFloat()) * (0.6 + 0.4 * left);
            Vec3 v = look.scale(speed).add(jitter(0.012 + 0.008 * k)).add(0, 0.003, 0).add(p.getDeltaMovement().scale(0.6));
            float size = 0.055f + 0.03f * Math.min(1.8f, k) + RNG.nextFloat() * 0.035f;
            Smoke.blow(m.add(jitter(0.035)).add(look.scale(RNG.nextFloat() * 0.12)), v, size, alpha);
        }
        Smoke.tint(0xFFFFFF);
        if (now + 60 >= s.exhaleUntil && s.exhaleStrength > 0) {
            if (s.exhaleStrength > 0.25f) sound(p, SoundEvents.FIRE_EXTINGUISH, 0.08f + 0.08f * s.exhaleStrength, 0.45f);
            s.exhaleUntil = 0; // once per breath
        }
    }

    /**
     * Vape tricks. Rings: "pup, pup, pup", one after the other. Jellyfish, as in real life: one
     * big slow ring first, then a breath straight through it. The breath opens into a bell just
     * ahead of the ring and drags thin arms behind.
     */
    private static final float JF_R0 = 0.15f, JF_V0 = 0.042f, JF_DRAG = 0.986f, JF_GROW = 0.0007f, JF_BREATH = 0.11f;

    /**
     * Ghost: a thick ball of smoke rolls slowly out of the mouth, hangs there for a moment and
     * is then sucked straight back in.
     */
    private static void ghost(Minecraft mc, Player p, SmokeState s, long t, Vec3 look, Vec3 from) {
        if (s.trickStep == 0) {
            s.trickStep = 1;
            s.trickGroup = Smoke.newGroup();
            Vec3 c = from.add(look.scale(0.05));
            for (int i = 0; i < 60; i++) {
                Vec3 off = jitter(0.13).add(look.scale(RNG.nextDouble() * 0.08));
                Smoke.ghostPuff(s.trickGroup, c.add(off), look.scale(0.05 + RNG.nextDouble() * 0.014).add(off.scale(0.04)),
                        0.07f + RNG.nextFloat() * 0.04f, 0.9f, 100);
            }
            sound(p, SoundEvents.FIRE_EXTINGUISH, 0.08f, 0.5f);
            return;
        }
        // hangs in the air, then back into the mouth (the target follows the head)
        if (t >= 1100 && t < 1750) {
            if (s.trickStep == 1) {
                s.trickStep = 2;
                sound(p, SoundEvents.BREEZE_INHALE, 0.35f, 1.6f);
            }
            int left = Math.max(1, (int) ((1750 - t) / 50));
            Smoke.steer(s.trickGroup, mouth(mc, p).add(look.scale(0.06)), left);
        }
        if (t >= 1750) {
            Smoke.dropGroup(s.trickGroup);
            s.trick = 0;
        }
    }

    private static void trick(Minecraft mc, Player p, SmokeState s, long now) {
        Smoke.tint(Config.Liquid.byIndex(s.liquid).rgb);
        try {
            trickBody(mc, p, s, now);
        } finally {
            Smoke.tint(0xFFFFFF);
        }
    }

    private static void trickBody(Minecraft mc, Player p, SmokeState s, long now) {
        long t = now - s.trickAt;
        Vec3 look = look(p);
        Vec3 from = mouth(mc, p).add(look.scale(0.15));
        if (s.trick == SmokeState.TRICK_RINGS) {
            while (s.trickStep < s.trickCount && t >= s.trickStep * 300L) {
                int i = s.trickStep++;
                float r = 0.07f + 0.01f * i, v = 0.085f - 0.006f * i;
                // Two rows of puffs, close together: a thick, closed ring.
                Smoke.ring(from, look, r, v, 0.0018f, 0.04f, 0.8f, 58);
                Smoke.ring(from.add(look.scale(0.012)), look, r * 0.86f, v, 0.0016f, 0.034f, 0.7f, 54);
                sound(p, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.35f, 0.75f + 0.05f * i);
            }
            if (s.trickStep >= s.trickCount) s.trick = 0;
            return;
        }
        if (s.trick == SmokeState.TRICK_GHOST) {
            ghost(mc, p, s, t, look, from);
            return;
        }
        // Jellyfish, as in real life: first a slow ring, then a softer breath straight through
        // it. Where the breath catches the ring the bell forms in front of it (the ring is its
        // rim) and the arms trail behind. Nothing rises: it glides on and lasts long.
        if (s.trickStep == 0) {
            s.trickStep = 1;
            s.trickFrom = from;
            s.trickDir = look;
            Smoke.ringFlat(from, look, JF_R0, JF_V0, JF_GROW, 0.038f, 0.95f, 280, JF_DRAG);
            Smoke.ringFlat(from.add(look.scale(0.014)), look, JF_R0 * 0.82f, JF_V0, JF_GROW * 0.8f, 0.032f, 0.88f, 276, JF_DRAG);
            sound(p, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.35f, 0.6f);
            return;
        }
        Vec3 o = s.trickFrom, d = s.trickDir;
        Vec3 u = Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        u = u.subtract(d.scale(u.dot(d))).normalize();
        Vec3 w = d.cross(u);
        float n = t / 50f; // ticks since the ring
        double ringDist = JF_V0 * (1 - Math.pow(JF_DRAG, n)) / (1 - JF_DRAG);
        double ringSpeed = JF_V0 * Math.pow(JF_DRAG, n);
        double ringR = JF_R0 + JF_GROW * (1 - Math.pow(JF_DRAG, n)) / (1 - JF_DRAG);
        Vec3 c = o.add(d.scale(ringDist));
        // 2. The breath: thinner, more see-through smoke, quicker than the ring.
        if (s.trickStep == 1 && t >= 550 && t < 1050) {
            Vec3 m = mouth(mc, p).add(look.scale(0.15));
            for (int i = 0; i < 3; i++) {
                Smoke.fine(m.add(jitter(0.02)), d.scale(JF_BREATH * (0.9 + 0.2 * RNG.nextDouble())).add(jitter(0.002)),
                        0.04f, 0.1f, 0.26f, 46, 0.95f, 0f, 0f);
            }
        }
        if (s.trickStep == 1 && t >= 550) {
            float k = (t - 550) / 50f;
            double breathDist = JF_BREATH * (1 - Math.pow(0.95, k)) / 0.05;
            if (breathDist >= ringDist - 0.02 || t > 2200) {
                // 3. Caught up: the bell bulges out in front of the ring.
                s.trickStep = 2;
                for (int i = 0; i < 5; i++) {
                    double a = Math.toRadians(14 + i * 17);
                    float rr = (float) (ringR * Math.cos(a)) + 0.01f;
                    Vec3 at = c.add(d.scale(ringR * 0.75 * Math.sin(a)));
                    Smoke.ringFlat(at, d, rr, (float) ringSpeed * 1.04f, 0.0004f, 0.036f, 0.78f, 230, JF_DRAG);
                }
                Smoke.fine(c.add(d.scale(ringR * 0.8)), d.scale(ringSpeed * 1.04), 0.07f, 0.13f, 0.7f, 230, JF_DRAG, 0f, 0f);
                sound(p, SoundEvents.FIRE_EXTINGUISH, 0.08f, 0.55f);
            }
        }
        // 4. The arms: thin streams from the rim, a bit slower, so they trail behind and wave.
        if (s.trickStep == 2) {
            if (t > 5200) {
                s.trick = 0;
                return;
            }
            float fade = 1f - Math.clamp((t - 3800) / 1400f, 0f, 1f);
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3 + 0.25 + 0.12 * Math.sin(t / 260.0 + i);
                Vec3 edge = u.scale(Math.cos(a)).add(w.scale(Math.sin(a)));
                Vec3 at = c.add(edge.scale(ringR * 0.9)).add(d.scale(-0.02));
                Smoke.fine(at, d.scale(ringSpeed * 0.55).add(edge.scale(-0.0006)), 0.022f, 0.04f, 0.55f * fade + 0.1f, 120, 0.97f, 0f, 0.0002f);
            }
        }
    }

    private static void puff(Minecraft mc, Vec3 at, float size, float rise, float alpha) {
        Smoke.blow(at, jitter(0.004).add(0, rise, 0), size, alpha);
    }

    private static void idleSmoke(Minecraft mc, Player p, SmokeState s, Smokable it) {
        if (it.tip) {
            Vec3 at = Tips.tip(p.getId());
            if (at == null) at = s.drawing ? mouth(mc, p).add(look(p).scale(0.45)) : hand(mc, p);
            // Every tick a little, more while drawing (the tip burns brighter).
            float size = it == Smokable.ZIGARRE ? 0.055f : 0.04f;
            Smoke.wisp(at, size, s.drawing ? 0.42f : 0.3f);
            if (s.drawing && RNG.nextBoolean()) Smoke.wisp(at, size * 1.3f, 0.3f);
        } else if (it == Smokable.VAPE) {
            Vec3 at = Tips.tip(p.getId());
            if (at != null && !s.drawing && RNG.nextInt(14) == 0) Smoke.wisp(at, 0.035f, 0.22f);
        } else if (it == Smokable.SHISHA) {
            Vec3 at = Tips.bowl(p.getId());
            if (at == null) at = behind(p);
            if (RNG.nextInt(s.drawing ? 1 : 2) == 0) Smoke.wisp(at, 0.06f, s.drawing ? 0.4f : 0.28f);
        }
    }

    /** Where the hookah bowl sits when we cannot see it (our own back in first person). */
    static Vec3 behind(Player p) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double s = p.getScale();
        return p.position().add(-fx * 0.42 * s, 1.72 * s, -fz * 0.42 * s);
    }

    // ---- where things are ----------------------------------------------------------------------

    static Vec3 look(Player p) {
        return p.getViewVector(1f);
    }

    /** Just in front of the mouth. In first person a bit further out so you see your own smoke. */
    static Vec3 mouth(Minecraft mc, Player p) {
        boolean firstPerson = p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
        Vec3 look = look(p);
        float sit = of(p.getUUID()).sit(DampfBarClient.now());
        return p.getEyePosition(1f).add(0, (-0.13 - SmokeState.SIT_DROP * sit) * p.getScale(), 0).add(look.scale((firstPerson ? 0.35 : 0.2) * p.getScale()));
    }

    /** Roughly where the off hand holds the thing when the arm is down. */
    static Vec3 hand(Minecraft mc, Player p) {
        float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f; // off hand is the other one
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);   // forward
        double rx = -fz, rz = fx;                       // to the right... of the model's left
        double s = p.getScale();
        return p.position().add((fx * 0.28 + rx * -side * 0.38) * s, 0.72 * s, (fz * 0.28 + rz * -side * 0.38) * s);
    }

    private static Vec3 jitter(double r) {
        return new Vec3((RNG.nextDouble() - 0.5) * 2 * r, (RNG.nextDouble() - 0.5) * 2 * r, (RNG.nextDouble() - 0.5) * 2 * r);
    }

    static void sound(Player p, SoundEvent e, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        volume *= Config.get().volume / 100f;
        if (volume <= 0f) return;
        mc.level.playLocalSound(p.getX(), p.getEyeY(), p.getZ(), e, SoundSource.PLAYERS, volume, pitch, false);
    }

    static void sound(Player p, net.minecraft.core.Holder<SoundEvent> e, float volume, float pitch) {
        sound(p, e.value(), volume, pitch);
    }
}
