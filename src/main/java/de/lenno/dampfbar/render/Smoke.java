package de.lenno.dampfbar.render;

import de.lenno.dampfbar.compat.Compat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.lenno.dampfbar.DampfBarClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Our own smoke. Deliberately not particles: it is drawn with the level like any other model, so
 * it shows even with particles on "minimal" or switched off by a mod (Sodium Extra and friends).
 * Each puff is a camera-facing quad with a soft cloud picture that thins out as it ages.
 */
public final class Smoke {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(DampfBarClient.MOD_ID, "textures/entity/smoke.png");
    private static final int MAX = 3200, FRAMES = 8;
    private static final List<Puff> PUFFS = new ArrayList<>();
    private static final Random RNG = new Random();

    private static final class Puff {
        double x, y, z, ox, oy, oz, vx, vy, vz;
        float size0, size1, alpha0, roll, spin, gray, sway, phase, drag, lift, fade = 2f;
        int group;
        boolean steered, outside, rain;
        int cr = 255, cg = 255, cb = 255;
        int age, life, light = 0xF000F0;
    }

    private Smoke() {
    }

    /** Tint for the next puffs (vape liquid); only a touch of it shows. */
    private static int tint = 0xFFFFFF;
    private static final float TINT = 0.3f;

    public static void tint(int rgb) {
        tint = rgb & 0xFFFFFF;
    }

    /** Wind this tick (blocks per tick squared), the same for everyone at the same game time. */
    private static double windX, windZ;

    /** Blown smoke: leaves fast, slows down, rises and spreads. */
    public static void blow(Vec3 at, Vec3 v, float size, float alpha) {
        Puff p = add(at, v, size, size * 3.3f, alpha, 44 + RNG.nextInt(30));
        p.drag = 0.9f;
        p.lift = 0.0022f;
        p.sway = 0.0005f;
    }

    /** A thin wisp curling up from a glowing tip. */
    public static void wisp(Vec3 at, float size, float alpha) {
        Puff p = add(at, new Vec3((RNG.nextFloat() - 0.5f) * 0.004, 0.012 + RNG.nextFloat() * 0.006, (RNG.nextFloat() - 0.5f) * 0.004),
                size, size * 3.2f, alpha, 38 + RNG.nextInt(20));
        p.drag = 0.96f;
        p.lift = 0.0009f;
        p.sway = 0.0005f;
    }

    /** One small puff with everything given: for the shapes (rings, jellyfish). */
    public static void fine(Vec3 at, Vec3 v, float size0, float size1, float alpha, int life, float drag, float lift, float sway) {
        Puff p = add(at, v, size0, size1, alpha, life);
        p.drag = drag;
        p.lift = lift;
        p.sway = sway;
        p.spin *= 0.4f;
        p.fade = 0.9f; // shapes stay thick and go late
    }

    /**
     * A smoke ring flying along {@code dir}: small puffs on a circle that slowly widens.
     * {@code squash} below 1 bends it into a dome (used for the jellyfish's bell).
     */
    public static void ring(Vec3 at, Vec3 dir, float radius, float speed, float grow, float puff, float alpha, int life) {
        ring(at, dir, radius, speed, grow, puff, alpha, life, 0.975f);
    }

    /** A ring that keeps going for a long time (jellyfish). */
    public static void ringSlow(Vec3 at, Vec3 dir, float radius, float speed, float grow, float puff, float alpha, int life) {
        ring(at, dir, radius, speed, grow, puff, alpha, life, 0.95f);
    }

    /** A ring that neither rises nor sways: it just glides (jellyfish). */
    public static void ringFlat(Vec3 at, Vec3 dir, float radius, float speed, float grow, float puff, float alpha, int life, float drag) {
        ring(at, dir, radius, speed, grow, puff, alpha, life, drag, 0f);
    }

    private static void ring(Vec3 at, Vec3 dir, float radius, float speed, float grow, float puff, float alpha, int life, float drag) {
        ring(at, dir, radius, speed, grow, puff, alpha, life, drag, 0.0002f);
    }

    private static void ring(Vec3 at, Vec3 dir, float radius, float speed, float grow, float puff, float alpha, int life, float drag, float lift) {
        Vec3 d = dir.normalize();
        Vec3 u = Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        u = u.subtract(d.scale(u.dot(d))).normalize();
        Vec3 w = d.cross(u);
        int n = Math.max(12, Math.round(radius * 6.283f / (puff * 0.5f)));
        float start = RNG.nextFloat() * 6.283f;
        for (int i = 0; i < n; i++) {
            double a = start + i * 6.283185 / n;
            Vec3 r = u.scale(Math.cos(a)).add(w.scale(Math.sin(a)));
            fine(at.add(r.scale(radius)), d.scale(speed).add(r.scale(grow)), puff, puff * 1.9f, alpha,
                    life + RNG.nextInt(6), drag, lift, 0f);
        }
    }

    private static Puff add(Vec3 at, Vec3 v, float size0, float size1, float alpha, int life) {
        Puff p = new Puff();
        p.x = p.ox = at.x;
        p.y = p.oy = at.y;
        p.z = p.oz = at.z;
        p.vx = v.x;
        p.vy = v.y;
        p.vz = v.z;
        p.size0 = size0;
        p.size1 = size1;
        p.alpha0 = alpha;
        p.life = life;
        p.roll = RNG.nextFloat() * 6.283f;
        p.spin = (RNG.nextFloat() - 0.5f) * 0.04f;
        p.gray = 0.84f + RNG.nextFloat() * 0.13f;
        p.phase = RNG.nextFloat() * 6.283f;
        if (tint != 0xFFFFFF) {
            p.cr = Math.round(255 * (1 - TINT + TINT * (tint >> 16 & 0xFF) / 255f));
            p.cg = Math.round(255 * (1 - TINT + TINT * (tint >> 8 & 0xFF) / 255f));
            p.cb = Math.round(255 * (1 - TINT + TINT * (tint & 0xFF) / 255f));
        }
        if (PUFFS.size() >= MAX) PUFFS.remove(0);
        PUFFS.add(p);
        return p;
    }

    private static int groups;

    public static int newGroup() {
        return ++groups;
    }

    /** One puff of a ghost: hardly moves by itself, does not rise. */
    public static void ghostPuff(int group, Vec3 at, Vec3 v, float size, float alpha, int life) {
        Puff p = add(at, v, size, size * 2.0f, alpha, life);
        p.drag = 0.9f;
        p.lift = 0f;
        p.sway = 0.0003f;
        p.fade = 0.6f;
        p.group = group;
    }

    /**
     * Pull a group of puffs to {@code to} so they arrive in {@code ticks} ticks, shrinking and
     * thinning out on the way (the ghost being breathed back in).
     */
    public static void steer(int group, Vec3 to, int ticks) {
        for (Puff p : PUFFS) {
            if (p.group != group) continue;
            if (!p.steered) {
                // freeze how it looks now and run a fresh life to the mouth
                float t = Math.min(1f, (float) p.age / p.life);
                float size = p.size0 + (p.size1 - p.size0) * (float) Math.sqrt(t);
                p.size0 = size;
                p.size1 = size * 0.25f;
                p.alpha0 = p.alpha0 * (float) Math.pow(1 - t, p.fade);
                p.steered = true;
                p.age = 0;
                p.life = ticks + 2;
                p.drag = 1f;
                p.lift = 0f;
                p.sway = 0f;
                p.fade = 0.4f;
            }
            p.vx = (to.x - p.x) / ticks;
            p.vy = (to.y - p.y) / ticks;
            p.vz = (to.z - p.z) / ticks;
        }
    }

    public static void dropGroup(int group) {
        PUFFS.removeIf(p -> p.group == group);
    }

    public static int count() {
        return PUFFS.size();
    }

    public static void clear() {
        PUFFS.clear();
    }

    public static void tick(ClientLevel level) {
        if (level == null) {
            PUFFS.clear();
            return;
        }
        BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
        // Wind: turns slowly and gusts a little; stronger in rain, more so in a thunderstorm.
        boolean wind = de.lenno.dampfbar.Config.get().wind;
        long gt = level.getGameTime();
        double ang = gt / 6000.0 * 6.283 + 0.7 * Math.sin(gt / 900.0);
        double str = 0.0011 * (1 + 0.5 * Math.sin(gt / 160.0)) * (level.isThundering() ? 3.2 : level.isRaining() ? 2.0 : 1.0);
        windX = wind ? Math.cos(ang) * str : 0;
        windZ = wind ? Math.sin(ang) * str : 0;
        PUFFS.removeIf(p -> {
            p.ox = p.x;
            p.oy = p.y;
            p.oz = p.z;
            if (++p.age >= p.life) return true;
            // Rain beats the smoke down: it thins out faster.
            if (p.rain && !p.steered && (p.age & 1) == 0 && ++p.age >= p.life) return true;
            if (p.outside && !p.steered) {
                double k = p.fade < 2f ? 0.4 : 1.0;
                p.vx += windX * k;
                p.vz += windZ * k;
            }
            p.vx = p.vx * p.drag + Math.sin(p.phase + p.age * 0.21) * p.sway;
            p.vz = p.vz * p.drag + Math.cos(p.phase + p.age * 0.17) * p.sway;
            p.vy = p.vy * p.drag + p.lift;
            p.x += p.vx;
            p.y += p.vy;
            p.z += p.vz;
            p.roll += p.spin;
            if ((p.age & 3) == 1) {
                bp.set(p.x, p.y, p.z);
                boolean loaded = level.hasChunkAt(bp);
                p.light = loaded ? Compat.light(level, bp) : 0xF000F0;
                p.outside = wind && loaded && level.canSeeSky(bp);
                p.rain = loaded && level.isRainingAt(bp);
            }
            return false;
        });
    }

    /**
     * Drawn after the translucent terrain (like the game's own particles). Before it, the smoke
     * would fill the depth buffer and the water behind it would not be drawn at all.
     */
    public static void register() {
        Compat.afterWater(RenderTypes.entityTranslucent(TEXTURE), () -> !PUFFS.isEmpty(), Smoke::render);
    }

    private static void render(Vec3 c, Quaternionf rot, PoseStack.Pose pose, VertexConsumer buf) {
        float pt = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        List<Puff> sorted = new ArrayList<>(PUFFS);
        // Back to front, so the soft edges blend over each other properly.
        sorted.sort(Comparator.comparingDouble((Puff p) -> -((p.x - c.x) * (p.x - c.x) + (p.y - c.y) * (p.y - c.y) + (p.z - c.z) * (p.z - c.z))));
        {
            Vector3f a = new Vector3f(), b = new Vector3f(), d = new Vector3f(), e = new Vector3f();
            Quaternionf q = new Quaternionf();
            for (Puff p : sorted) {
                float t = (p.age + pt) / p.life;
                if (t >= 1) continue;
                float size = p.size0 + (p.size1 - p.size0) * (float) Math.sqrt(t);
                // Fade in quickly, then out.
                float alpha = p.alpha0 * (p.steered ? 1f : Math.min(1f, t * 8f)) * (float) Math.pow(1 - t, p.fade);
                if (alpha < 0.01f) continue;
                float x = (float) (p.ox + (p.x - p.ox) * pt - c.x);
                float y = (float) (p.oy + (p.y - p.oy) * pt - c.y);
                float z = (float) (p.oz + (p.z - p.oz) * pt - c.z);
                q.set(rot).rotateZ(p.roll + p.spin * pt);
                int frame = Math.min(FRAMES - 1, (int) ((p.fade < 2f ? t * t : t) * FRAMES));
                float u0 = frame / (float) FRAMES, u1 = (frame + 1) / (float) FRAMES;
                int g = (int) (p.gray * 255), al = (int) (alpha * 255);
                quad(buf, pose, q, x, y, z, size, u0, u1, g * p.cr / 255, g * p.cg / 255, Math.min(255, (g + 4) * p.cb / 255), al, p.light, a, b, d, e);
            }
        }
    }

    private static void quad(VertexConsumer buf, PoseStack.Pose pose, Quaternionf q, float x, float y, float z, float s,
                             float u0, float u1, int r, int g, int bl, int al, int light, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
        q.transform(a.set(s, -s, 0)).add(x, y, z);
        q.transform(b.set(s, s, 0)).add(x, y, z);
        q.transform(c.set(-s, s, 0)).add(x, y, z);
        q.transform(d.set(-s, -s, 0)).add(x, y, z);
        vertex(buf, pose, a, u1, 1, r, g, bl, al, light);
        vertex(buf, pose, b, u1, 0, r, g, bl, al, light);
        vertex(buf, pose, c, u0, 0, r, g, bl, al, light);
        vertex(buf, pose, d, u0, 1, r, g, bl, al, light);
    }

    private static void vertex(VertexConsumer buf, PoseStack.Pose pose, Vector3f v, float u, float w, int r, int g, int b, int al, int light) {
        buf.addVertex(pose, v.x, v.y, v.z).setColor(r, g, b, al).setUv(u, w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
