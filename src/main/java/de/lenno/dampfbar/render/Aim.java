package de.lenno.dampfbar.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lenno.dampfbar.Smokable;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Third person: where the thing is when it is in the mouth, and how the arms get there.
 * <p>
 * The mouth is a fixed spot on the head, so the thing is placed from the head and always sits
 * between the lips, wherever the player looks. The arm is then turned so that the fingers end
 * up exactly at the thing (and the lighter exactly under its tip), instead of the other way
 * round.
 */
public final class Aim {

    /** The lips, on the head part (pixels; the head is 8 wide, its bottom is y = 0). */
    private static final Vector3f LIPS = new Vector3f(0, -1.55f, -4.0f);
    /** How far the mouth end goes in between the lips. */
    private static final float INSIDE = 0.35f;

    private Aim() {
    }

    /** A model part's own transform (model space, blocks). */
    public static Matrix4f of(ModelPart part) {
        PoseStack ps = new PoseStack();
        part.translateAndRotate(ps);
        return new Matrix4f(ps.last().pose());
    }

    /** The corner of the mouth (head pixels): the left one, a little up. */
    private static final Vector3f CORNER = new Vector3f(1.55f, -1.6f, -4.0f);

    /** From head part space to prop space, for the thing sitting in the mouth. */
    public static Matrix4f inMouth(Smokable item, boolean rightCorner) {
        return inMouth(item, rightCorner, false);
    }

    /** {@code corner}: in the corner of the mouth (AFK pose) instead of between the lips. */
    public static Matrix4f inMouth(Smokable item, boolean rightCorner, boolean corner) {
        if (corner) {
            // Hanging out of the corner on the lighter hand's side (so that hand reaches the tip
            // from below): turned outwards and drooping down. The model's right is -X.
            float side = rightCorner ? -1f : 1f;
            return new Matrix4f().translate(side * CORNER.x / 16f, CORNER.y / 16f, CORNER.z / 16f)
                    .rotateY((float) Math.PI - side * 0.38f).rotateX(-0.3f)
                    .translate(0, 0, -(Props.mouthEnd(item) + INSIDE) / 16f);
        }
        // Most things droop a little; the pipe's stem comes out level, a vape points up a bit,
        // the bong hangs from the lips down in front of the chest.
        float droop = switch (item) {
            case PFEIFE -> 0f;
            case BONG -> 1.2f;
            case VAPE, SHISHA -> -0.12f;
            default -> 0.14f;
        };
        return new Matrix4f().translate(LIPS.x / 16f, LIPS.y / 16f, LIPS.z / 16f)
                .rotateY((float) Math.PI).rotateX(-droop)
                .translate(0, 0, -(Props.mouthEnd(item) + INSIDE) / 16f);
    }

    /** How far the thing has gone into the mouth (0 hand .. 1 mouth). */
    public static float mouthWeight(de.lenno.dampfbar.SmokeState.Pose pose) {
        if (pose.item() == null) return 0f;
        return ramp(pose.offRaise(), 0.2f, 0.8f);
    }

    /**
     * From head part space to lighter space, for the lighter held under the glowing end: its
     * flame (4 pixels above the lighter's origin) reaches the tip from below.
     */
    public static Matrix4f lighterAtTip(Smokable item, float burn, boolean rightCorner) {
        Vector3f tip = Props.tip(item, burn);
        if (tip == null) tip = new Vector3f();
        Vector3f at = inMouth(item, rightCorner).transformPosition(new Vector3f(tip));
        return new Matrix4f().translate(at.x, at.y + 3.7f / 16f, at.z - 0.1f / 16f).rotateY((float) Math.PI);
    }

    /**
     * Turn an arm so the point {@code hand} on it (arm part space, pixels) comes to {@code target}
     * (model space, pixels). The arm cannot stretch, so what is missing in length is made up by
     * moving the shoulder a little. {@code r}: 0 leaves the arm as it is, 1 is all the way.
     */
    public static void reach(ModelPart arm, Vector3f hand, Vector3f target, float r) {
        if (r <= 0) return;
        float dx = target.x - arm.x, dy = target.y - arm.y, dz = target.z - arm.z;
        float len = hand.length(), dist = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 0.001f) return;
        float k = len / dist;
        float nx = dx * k, ny = dy * k, nz = dz * k;
        // The part turns Z, then Y, then X on its own axes: X (first) lifts, Y (then) swings.
        float rad = Mth.sqrt(hand.y * hand.y + hand.z * hand.z);
        float psi = (float) Math.atan2(hand.z, hand.y);
        float sum = -(float) Math.acos(Math.clamp(ny / rad, -1f, 1f));
        float xRot = sum - psi;
        float z1 = rad * Mth.sin(sum);
        float yRot = (float) (Math.atan2(nx, nz) - Math.atan2(hand.x, z1));
        arm.xRot = Mth.rotLerpRad(r, arm.xRot, xRot);
        arm.yRot = Mth.rotLerpRad(r, arm.yRot, yRot);
        arm.zRot = Mth.rotLerpRad(r, arm.zRot, 0f);
        // What is left over (too short or too long): shift the shoulder by it.
        float f = (dist - len) / dist * r;
        arm.x += dx * f;
        arm.y += dy * f;
        arm.z += dz * f;
    }

    /** 0 below a, 1 above b, smooth in between: how far the thing has moved to the mouth. */
    public static float ramp(float x, float a, float b) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    /** Blend two placements: position on a straight line, rotation the short way round. */
    public static Matrix4f blend(Matrix4f a, Matrix4f b, float r) {
        if (r <= 0) return a;
        if (r >= 1) return b;
        Vector3f pa = a.getTranslation(new Vector3f()), pb = b.getTranslation(new Vector3f());
        Quaternionf qa = a.getNormalizedRotation(new Quaternionf()), qb = b.getNormalizedRotation(new Quaternionf());
        return new Matrix4f().translate(pa.lerp(pb, r)).rotate(qa.slerp(qb, r));
    }
}
