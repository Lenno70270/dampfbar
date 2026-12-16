package de.lenno.dampfbar.render;

import de.lenno.dampfbar.compat.Compat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lenno.dampfbar.DampfBarClient;
import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.Smokable;
import de.lenno.dampfbar.Smokers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The hookah standing on the ground in front of everyone who sits with one (us too, so we see
 * it in first person). Drawn in the world, not on the player, so it stays put.
 */
public final class Hookahs {

    /** How far in front of the feet it stands, and how big it is. */
    private static final float AHEAD = 1.0f, SCALE = 0.95f;

    private Hookahs() {
    }

    /**
     * The hose in one piece: out of the port, down onto the ground, along it, and up to the
     * mouthpiece in the hand. A smooth curve that never goes below the ground.
     */
    private static void hose(PoseStack ps, SubmitNodeCollector c, Player p, Vec3 a, Vec3 feet, Vec3 hookahAt, Vec3 cam, int light) {
        if (a == null) return;
        Vec3 b = Tips.hoseEnd(p.getId());
        if (b == null) b = feet.add(0, 0.35 * p.getScale(), 0);
        if (b.distanceTo(a) > 3.0) {
            b = feet.add(0, 0.35 * p.getScale(), 0);
        }
        double ground = feet.y + 0.035 * p.getScale();
        Vec3 out = a.subtract(hookahAt.x, a.y, hookahAt.z).multiply(1, 0, 1);
        out = out.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : out.normalize();
        Vec3 a1 = a.add(out.scale(0.35)).with(net.minecraft.core.Direction.Axis.Y, ground - 0.25);
        Vec3 b1 = new Vec3(b.x, ground - 0.35, b.z).add(hookahAt.subtract(b).multiply(1, 0, 1).scale(0.15));
        int n = 22;
        Vec3 prev = a;
        float k = (float) (SCALE * p.getScale());
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n, u = 1 - t;
            Vec3 q = a.scale(u * u * u).add(a1.scale(3 * u * u * t)).add(b1.scale(3 * u * t * t)).add(b.scale(t * t * t));
            if (q.y < ground) q = new Vec3(q.x, ground, q.z);
            Props.submitHose(ps, c,
                    new org.joml.Vector3f((float) (prev.x - cam.x), (float) (prev.y - cam.y), (float) (prev.z - cam.z)),
                    new org.joml.Vector3f((float) (q.x - cam.x), (float) (q.y - cam.y), (float) (q.z - cam.z)), k, light);
            prev = q;
        }
    }

    /** Where someone's hookah stands on the ground. */
    public static Vec3 hookahAt(Player p, SmokeState s, float pt) {
        float yaw = s.anchored ? s.anchorYaw : p.getYRot();
        double scale = p.getScale();
        Vec3 feet = p.getPosition(pt);
        float yr = yaw * Mth.DEG_TO_RAD;
        return feet.add(-Mth.sin(yr) * AHEAD * scale, 0, Mth.cos(yr) * AHEAD * scale);
    }

    /**
     * Someone close by sits with a hookah that nobody shares yet: we can take its second hose.
     * Null if there is none within reach.
     */
    public static Player shareable(Minecraft mc, Player me) {
        long now = DampfBarClient.now();
        Player best = null;
        double bestD = 2.6;
        for (Player p : mc.level.players()) {
            if (p == me) continue;
            SmokeState s = Smokers.peek(p.getUUID());
            if (s == null || s.item != Smokable.SHISHA || s.shareWith != null || s.sit(now) < 0.9f) continue;
            boolean taken = false;
            for (Player o : mc.level.players()) {
                SmokeState os = Smokers.peek(o.getUUID());
                if (o != me && os != null && p.getUUID().equals(os.shareWith) && os.item == Smokable.SHISHA) taken = true;
            }
            if (taken) continue;
            double d = hookahAt(p, s, 1f).distanceTo(me.position());
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    public static void render(PoseStack ps, SubmitNodeCollector c, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = DampfBarClient.now();
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (Player p : mc.level.players()) {
            SmokeState s = Smokers.peek(p.getUUID());
            if (s == null || s.sit(now) < 0.35f || p.isInvisible()) continue;
            SmokeState.Pose pose = s.pose(now);
            if (pose.item() != Smokable.SHISHA && s.outItem != Smokable.SHISHA) continue;
            float yaw = s.anchored ? s.anchorYaw : p.getYRot();
            double scale = p.getScale();
            Vec3 feet = p.getPosition(pt);
            if (s.shareWith != null) {
                // Sitting with someone else: only our hose, from the second port of their hookah.
                Player host = mc.level.getPlayerByUUID(s.shareWith);
                SmokeState hs = host == null ? null : Smokers.peek(host.getUUID());
                Vec3 a = host == null ? null : Tips.port2(host.getId());
                if (hs == null || hs.item != Smokable.SHISHA || a == null || pose.item() != Smokable.SHISHA) continue;
                Vec3 hat = hookahAt(host, hs, pt);
                hose(ps, c, p, a, feet, hat, cam, Compat.light(mc.level, BlockPos.containing(hat.add(0, 0.5, 0))));
                continue;
            }
            Vec3 at = hookahAt(p, s, pt);
            int light = Compat.light(mc.level, BlockPos.containing(at.add(0, 0.5, 0)));

            ps.pushPose();
            ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            // Same turn as an entity facing the smoker's way, then model space (y down).
            Compat.rotate(ps, Axis.YP.rotationDegrees(180f - yaw));
            ps.scale(-1, -1, 1);
            float k = (float) (SCALE * scale);
            ps.scale(k, k, k);
            // Foot on the ground; the smoker sits towards +Z, where the hose goes.
            ps.translate(0, -11.1f / 16f, 0);
            Props.submitHookah(pose, ps, c, light);
            Tips.bowl(p.getId(), ps, Props.hookahTip());
            Tips.port(p.getId(), ps, Props.hookahPort());
            Tips.port2(p.getId(), ps, Props.hookahPort2());
            ps.popPose();
            Vec3 a = Tips.port(p.getId());
            if (a != null) hose(ps, c, p, a, feet, at, cam, light);
        }
    }
}
