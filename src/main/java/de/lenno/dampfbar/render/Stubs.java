package de.lenno.dampfbar.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.Smokable;
import de.lenno.dampfbar.compat.Compat;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Flicked-away stubs: they fly in an arc, land, glow and smoke a little, then are gone. */
public final class Stubs {

    private static final int LIE_TICKS = 240, MAX = 40;

    private static final class Stub {
        Smokable item;
        float burn, yaw, spin, pitch;
        double x, y, z, ox, oy, oz, vx, vy, vz;
        int age, landedAt = -1;
    }

    private static final List<Stub> STUBS = new ArrayList<>();

    private Stubs() {
    }

    public static void flick(Smokable item, float burn, Vec3 from, Vec3 v) {
        Stub s = new Stub();
        s.item = item;
        s.burn = burn;
        s.x = s.ox = from.x;
        s.y = s.oy = from.y;
        s.z = s.oz = from.z;
        s.vx = v.x;
        s.vy = v.y;
        s.vz = v.z;
        s.yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
        s.spin = 38f;
        if (STUBS.size() >= MAX) STUBS.remove(0);
        STUBS.add(s);
    }

    public static int count() {
        return STUBS.size();
    }

    public static void clear() {
        STUBS.clear();
    }

    public static void tick(ClientLevel level) {
        if (level == null) {
            STUBS.clear();
            return;
        }
        BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
        STUBS.removeIf(s -> {
            s.age++;
            s.ox = s.x;
            s.oy = s.y;
            s.oz = s.z;
            if (s.landedAt >= 0) {
                int lying = s.age - s.landedAt;
                if (lying < 70 && lying % 3 == 0) Smoke.wisp(new Vec3(s.x, s.y + 0.03, s.z), 0.03f, 0.26f);
                return lying > LIE_TICKS;
            }
            s.vy -= 0.045;
            s.vx *= 0.985;
            s.vz *= 0.985;
            double nx = s.x + s.vx, ny = s.y + s.vy, nz = s.z + s.vz;
            bp.set(nx, ny, nz);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
                if (s.vy < 0 && level.getBlockState(bp.above()).getCollisionShape(level, bp.above()).isEmpty()) {
                    // Landed on top of a block.
                    s.x = nx;
                    s.z = nz;
                    s.y = bp.getY() + level.getBlockState(bp).getCollisionShape(level, bp).max(net.minecraft.core.Direction.Axis.Y) + 0.03;
                    s.landedAt = s.age;
                    s.pitch = 0;
                    return false;
                }
                // Hit a wall: drop straight down.
                s.vx = 0;
                s.vz = 0;
                if (s.vy > 0) s.vy = 0;
                s.y += s.vy;
                return s.age > 400;
            }
            s.x = nx;
            s.y = ny;
            s.z = nz;
            s.pitch += s.spin;
            if (s.age % 2 == 0) Smoke.wisp(new Vec3(s.x, s.y, s.z), 0.025f, 0.24f);
            return s.age > 400;
        });
    }

    public static void render(PoseStack ps, SubmitNodeCollector c, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        if (STUBS.isEmpty() || mc.level == null) return;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (Stub s : STUBS) {
            double x = s.ox + (s.x - s.ox) * pt, y = s.oy + (s.y - s.oy) * pt, z = s.oz + (s.z - s.oz) * pt;
            int light = Compat.light(mc.level, BlockPos.containing(x, y + 0.1, z));
            float glow = s.landedAt < 0 ? 0.6f : Math.max(0f, 0.6f - (s.age - s.landedAt) / 100f);
            SmokeState.Pose pose = new SmokeState.Pose(s.item, 0, 0, false, 0, glow, 0, 0, s.burn, 0xFFFFFFFF, 0, 0, 1, 0);
            ps.pushPose();
            ps.translate(x - cam.x, y - cam.y, z - cam.z);
            Compat.rotate(ps, Axis.YP.rotationDegrees(-s.yaw));
            Compat.rotate(ps, Axis.XP.rotationDegrees(s.landedAt < 0 ? s.pitch + s.spin * pt : 0));
            // Centre it on its middle so it tumbles round itself.
            ps.translate(0, 0, -Props.middle(s.item, s.burn) / 16f);
            Props.submit(s.item, pose, ps, c, light);
            ps.popPose();
        }
    }
}
