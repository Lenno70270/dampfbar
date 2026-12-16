package de.lenno.dampfbar.render;

import de.lenno.dampfbar.compat.Compat;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Where each player's glowing tip (and hookah bowl) really is, taken from the renderers every
 * frame, so the smoke comes out of the model and not out of a guess.
 */
public final class Tips {

    private record Seen(Vec3 pos, long at) {
    }

    private static final Map<Integer, Seen> TIP = new HashMap<>(), BOWL = new HashMap<>(),
            PORT = new HashMap<>(), PORT2 = new HashMap<>(), HOSE = new HashMap<>();
    private static final long FRESH_MS = 250;

    private Tips() {
    }

    /** Third person: the pose stack is relative to the camera. */
    public static void tip(int entityId, PoseStack ps, Vector3f local) {
        TIP.put(entityId, new Seen(world(ps, local), System.currentTimeMillis()));
    }

    public static void bowl(int entityId, PoseStack ps, Vector3f local) {
        BOWL.put(entityId, new Seen(world(ps, local), System.currentTimeMillis()));
    }

    public static void port(int entityId, PoseStack ps, Vector3f local) {
        PORT.put(entityId, new Seen(world(ps, local), System.currentTimeMillis()));
    }

    public static void hoseEnd(int entityId, PoseStack ps, Vector3f local) {
        HOSE.put(entityId, new Seen(world(ps, local), System.currentTimeMillis()));
    }

    public static void firstPersonHoseEnd(int entityId, PoseStack ps, Vector3f local) {
        HOSE.put(entityId, new Seen(firstPersonWorld(ps, local), System.currentTimeMillis()));
    }

    public static void port2(int entityId, PoseStack ps, Vector3f local) {
        PORT2.put(entityId, new Seen(world(ps, local), System.currentTimeMillis()));
    }

    public static Vec3 port2(int entityId) {
        return fresh(PORT2.get(entityId));
    }

    public static Vec3 port(int entityId) {
        return fresh(PORT.get(entityId));
    }

    public static Vec3 hoseEnd(int entityId) {
        return fresh(HOSE.get(entityId));
    }

    /**
     * First person: the hand is drawn in view space with its own field of view. Turn the point
     * into the world so it lands on the same spot of the screen.
     */
    public static void firstPersonTip(int entityId, PoseStack ps, Vector3f local) {
        TIP.put(entityId, new Seen(firstPersonWorld(ps, local), System.currentTimeMillis()));
    }

    private static Vec3 firstPersonWorld(PoseStack ps, Vector3f local) {
        Minecraft mc = Minecraft.getInstance();
        Vector3f v = ps.last().pose().transformPosition(local, new Vector3f());
        // The game starts the hand's pose stack with the inverse view rotation (the model-view
        // matrix adds it back), so v is camera-relative but already turned into world axes.
        // Turn it into view space first: the field-of-view fix only works there.
        Quaternionf rot = new Quaternionf(Compat.camera().rotation());
        rot.transformInverse(v);
        // The hand is drawn with a 70 degree field of view, the world with the player's.
        double worldFov = Math.toRadians(mc.options.fov().get());
        float k = (float) (Math.tan(worldFov / 2) / Math.tan(Math.toRadians(70) / 2));
        v.x *= k;
        v.y *= k;
        rot.transform(v);
        Vec3 cam = Compat.camera().position();
        return cam.add(v.x, v.y, v.z);
    }

    private static Vec3 world(PoseStack ps, Vector3f local) {
        Vector3f v = ps.last().pose().transformPosition(local, new Vector3f());
        Vec3 cam = Compat.camera().position();
        return cam.add(v.x, v.y, v.z);
    }

    public static Vec3 tip(int entityId) {
        return fresh(TIP.get(entityId));
    }

    public static Vec3 bowl(int entityId) {
        return fresh(BOWL.get(entityId));
    }

    private static Vec3 fresh(Seen s) {
        return s != null && System.currentTimeMillis() - s.at() < FRESH_MS ? s.pos() : null;
    }

    public static void clear() {
        TIP.clear();
        BOWL.clear();
        PORT.clear();
        PORT2.clear();
        HOSE.clear();
    }
}
