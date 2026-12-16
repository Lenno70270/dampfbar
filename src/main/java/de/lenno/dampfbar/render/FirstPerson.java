package de.lenno.dampfbar.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lenno.dampfbar.DampfBarClient;
import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.Smokable;
import de.lenno.dampfbar.Smokers;
import de.lenno.dampfbar.compat.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * First person, laid out like a real point-of-view shot (everything in view space: x right,
 * y up, -z ahead, in blocks; the mouth sits just below the eyes):
 * <ul>
 *   <li>At rest the off hand is low in the corner, the thing between the fingers, glowing end
 *       pointing ahead.</li>
 *   <li>Lighting: the cigarette goes into the mouth and sticks out from the bottom of the view,
 *       glowing end ahead. The off hand cups round the tip, the main hand comes up from below
 *       with the lighter and the flame touches the tip.</li>
 *   <li>Drawing: the thing is in the mouth, the fingers hold it just in front of the lips.</li>
 * </ul>
 * Arms are placed by where the fist should be and which way the forearm points.
 */
public final class FirstPerson {

    /** How each game version draws a bare arm. */
    public interface Hands {
        /** The arm's model part (for its offset). */
        ModelPart part(HumanoidArm arm);

        /** Draw the arm; the pose stack is already where the part's own transform starts. */
        void render(PoseStack ps, HumanoidArm arm);
    }

    private FirstPerson() {
    }

    /** The lips, in view space. */
    private static final Vector3f MOUTH = new Vector3f(0f, -0.20f, -0.18f);
    /** The thing points ahead and a little up out of the mouth. */
    private static final Vector3f MOUTH_DIR = new Vector3f(0f, 0.2f, -1f).normalize();
    /** While lighting the cigarette sits higher in view, so tip, flame and lighter are all seen. */
    private static final Vector3f MOUTH_LIGHTING = new Vector3f(0f, -0.13f, -0.18f);
    /** In first person things are drawn thinner and a bit shorter (the models are chunky). */
    private static final float THIN_REST = 0.7f, THIN_MOUTH = 0.45f, LEN = 0.85f;
    private static final float LIGHTER_SCALE = 0.55f;
    private static final Vector3f UP = new Vector3f(0, 1, 0);
    /** Which side of the view the corner cigarette hangs on: the lighter hand's side. */
    private static float cornerX = 1f;

    /**
     * Draws a hand if smoking needs it; returns true when it did (the game then skips its own).
     */
    public static boolean draw(InteractionHand hand, HumanoidArm mainArm, boolean invisible, PoseStack ps,
                               SubmitNodeCollector c, int light, Hands hands) {
        SmokeState s = Smokers.local();
        long now = DampfBarClient.now();
        cornerX = mainArm == HumanoidArm.RIGHT ? 1f : -1f;
        SmokeState.Pose p = s.pose(now);
        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? mainArm : mainArm.getOpposite();
        float sx = arm == HumanoidArm.RIGHT ? 1f : -1f; // which side of the view this hand is on

        if (!mainHand && (p.item() != null || p.flick() > 0 || p.reach() > 0)) {
            drawOffHand(ps, c, light, arm, sx, hands, invisible, p, s.lighting(now));
            return true;
        } else if (mainHand && p.lighter()) {
            drawLighterHand(ps, c, light, arm, sx, hands, invisible, p);
            return true;
        }
        return false;
    }

    // ---- the off hand and the thing it holds ---------------------------------------------------

    private static void drawOffHand(PoseStack ps, SubmitNodeCollector c, int light, HumanoidArm arm, float sx,
                             Hands hands, boolean invisible, SmokeState.Pose p, boolean lighting) {
        Smokable item = p.item();
        float r = smooth(p.offRaise());
        boolean cup = lighting && item != null && item.lighter;
        // In the corner of the mouth: no hand needed except to light it and to flick it away.
        float cornerAmt = item == null ? 0f : p.corner();
        if (cornerAmt >= 1f && r == 0 && p.flick() == 0) {
            drawInMouth(ps, c, light, item, p);
            return;
        }

        // Fist and forearm direction: at rest, and up at the face.
        Vector3f restFist = new Vector3f(sx * 0.30f, -0.34f, -0.52f);
        Vector3f restDir = dir(sx * -0.25f, 0.8f, -0.55f);
        Vector3f upFist, upDir;
        if (cup && item != null) {
            // Cupped round the glowing tip, a little to the side and nearer.
            Vector3f tip = mouthTip(item, true);
            upFist = tip.add(sx * 0.14f, -0.07f, 0.05f, new Vector3f());
            upDir = dir(sx * -0.8f, 0.4f, -0.45f);
        } else {
            // Fingers on the thing just in front of the lips.
            upFist = new Vector3f(sx * 0.07f, -0.22f, -0.40f);
            upDir = dir(sx * -0.45f, 0.55f, -0.7f);
        }
        Vector3f fist = new Vector3f(restFist).lerp(upFist, r);
        Vector3f fdir = new Vector3f(restDir).lerp(upDir, r).normalize();
        // Putting it out: a quick flick of the wrist.
        fist.add(0, 0.10f * p.flick(), -0.05f * p.flick());
        // Handing it over: the hand goes out to the front.
        Vector3f reachOff = new Vector3f(sx * -0.14f, 0.17f, -0.32f).mul(smooth(p.reach()));
        fist.add(reachOff);
        drawArm(ps, c, light, arm, hands, invisible, fist, fdir);

        if (item == null) return;
        // The thing: held at the fist at rest, in the mouth when up.
        Vector3f restPos = new Vector3f(fdir).mul(0.035f).add(restFist);
        Quaternionf restRot = restRotation(item, sx);
        float restShift = switch (item) {
            case VAPE, BONG -> -1.6f;
            case SHISHA -> -0.5f;
            case PFEIFE -> -2.0f;
            default -> 0f;
        };
        Vector3f mdir = mouthDir(item, false);
        Vector3f mouthPos = new Vector3f(mdir).mul(-mouthEnd(item) * LEN / 16f).add(mouthAt(item, cup, false));
        Quaternionf mouthRot = frame(mdir, item == Smokable.BONG ? new Vector3f(0, 0, -1) : UP);
        Vector3f pos = restPos.lerp(mouthPos, r);
        Quaternionf rot = restRot.slerp(mouthRot, r);
        if (cornerAmt > 0) {
            // AFK pose: on its way into (or out of) the corner of the mouth.
            Vector3f cdir = mouthDir(item, true);
            Vector3f cpos = new Vector3f(cdir).mul(-mouthEnd(item) * LEN / 16f).add(mouthAt(item, false, true));
            float k = smooth(cornerAmt);
            pos.lerp(cpos, k);
            rot.slerp(frame(cdir, UP), k);
            r = Math.max(r, k);
        }
        pos.add(reachOff);
        ps.pushPose();
        ps.translate(pos.x, pos.y, pos.z);
        Compat.rotate(ps, rot);
        float thin = THIN_REST + (THIN_MOUTH - THIN_REST) * r;
        ps.scale(thin, thin, LEN);
        ps.translate(0, 0, restShift * (1 - r) / 16f);
        Props.submit(item, p, ps, c, light);
        if (item == Smokable.SHISHA && Minecraft.getInstance().player != null) {
            Tips.firstPersonHoseEnd(Minecraft.getInstance().player.getId(), ps, Props.hoseEnd());
        }
        Vector3f tip = Props.tip(item, p.burn());
        if (tip != null && Minecraft.getInstance().player != null) {
            Tips.firstPersonTip(Minecraft.getInstance().player.getId(), ps, tip);
        }
        ps.popPose();
    }

    /** Just the thing in the mouth, no hand (corner cigarette). */
    private static void drawInMouth(PoseStack ps, SubmitNodeCollector c, int light, Smokable item, SmokeState.Pose p) {
        Vector3f mdir = mouthDir(item, true);
        Vector3f pos = new Vector3f(mdir).mul(-mouthEnd(item) * LEN / 16f).add(mouthAt(item, false, true));
        ps.pushPose();
        ps.translate(pos.x, pos.y, pos.z);
        Compat.rotate(ps, frame(mdir, UP));
        ps.scale(THIN_MOUTH, THIN_MOUTH, LEN);
        Props.submit(item, p, ps, c, light);
        Vector3f tip = Props.tip(item, p.burn());
        if (tip != null && Minecraft.getInstance().player != null) {
            Tips.firstPersonTip(Minecraft.getInstance().player.getId(), ps, tip);
        }
        ps.popPose();
    }

    /** Where the mouth end sits in view. */
    private static Vector3f mouthAt(Smokable item, boolean lighting, boolean corner) {
        Vector3f m = new Vector3f(lighting ? MOUTH_LIGHTING : MOUTH);
        if (corner) m.add(cornerX * 0.04f, 0.0f, 0.01f);
        return m;
    }

    /** Which way the thing points out of the mouth. */
    private static Vector3f mouthDir(Smokable item, boolean corner) {
        if (corner) return dir(cornerX * 0.8f, -0.02f, -1f);
        if (item == Smokable.BONG) return dir(0, -0.93f, -0.37f);
        return MOUTH_DIR;
    }

    /** How the thing sits in the hand at rest: glowing end ahead and a bit up and inward. */
    private static Quaternionf restRotation(Smokable item, float sx) {
        return switch (item) {
            // Upright in the fist, mouthpiece up.
            case VAPE, SHISHA, BONG -> frame(dir(sx * 0.1f, -1f, 0.25f), new Vector3f(0, 0, 1));
            // Bowl in the palm, stem pointing ahead.
            case PFEIFE -> frame(dir(sx * 0.25f, 0.1f, 1f), UP);
            default -> frame(dir(sx * -0.35f, 0.5f, -0.8f), UP);
        };
    }

    // ---- the main hand with the lighter --------------------------------------------------------

    private static void drawLighterHand(PoseStack ps, SubmitNodeCollector c, int light, HumanoidArm arm, float sx,
                                 Hands hands, boolean invisible, SmokeState.Pose p) {
        Smokable item = Smokers.local().item;
        if (item == null) return;
        float r = smooth(p.mainRaise());
        // The flame's top just reaches the tip from below.
        Vector3f lighterAt = mouthTip(item, true).add(sx * 0.042f, -0.27f * LIGHTER_SCALE + 0.015f, -0.03f, new Vector3f());
        Vector3f handDir = dir(sx * -0.75f, 0.55f, -0.35f);
        Vector3f upFist = new Vector3f(handDir).mul(-0.08f).add(lighterAt);
        Vector3f downFist = new Vector3f(sx * 0.6f, -0.8f, -0.55f);
        Vector3f fist = downFist.lerp(upFist, r);
        drawArm(ps, c, light, arm, hands, invisible, fist, handDir);

        Vector3f at = new Vector3f(lighterAt).sub(upFist).add(fist);
        ps.pushPose();
        ps.translate(at.x, at.y, at.z);
        // Upright (the lighter's -Y is up), turned a little towards the middle.
        Compat.rotate(ps, frame(dir(sx * -0.3f, 0, -1f), UP));
        ps.scale(LIGHTER_SCALE, LIGHTER_SCALE, LIGHTER_SCALE);
        Props.submitLighter(p, ps, c, light);
        ps.popPose();
    }

    // ---- helpers -------------------------------------------------------------------------------

    /** Where the glowing end is when the thing is in the mouth. */
    private static Vector3f mouthTip(Smokable item, boolean lighting) {
        Vector3f t = Props.tip(item);
        float tipZ = t == null ? 0 : t.z * 16f;
        return new Vector3f(mouthDir(item, false)).mul((tipZ - mouthEnd(item)) * LEN / 16f).add(mouthAt(item, lighting, false));
    }

    /** The mouth end of each thing, in prop pixels. */
    private static float mouthEnd(Smokable item) {
        return Props.mouthEnd(item);
    }

    /**
     * Draw an arm so its fist ends at {@code fist} with the forearm pointing along {@code fdir}.
     * Undoes the arm part's own offset, so it is placed exactly.
     */
    private static void drawArm(PoseStack ps, SubmitNodeCollector c, int light, HumanoidArm arm, Hands hands,
                         boolean invisible, Vector3f fist, Vector3f fdir) {
        if (invisible) return;
        ModelPart part = hands.part(arm);
        PartPose init = part.getInitialPose();
        float zRot = arm == HumanoidArm.LEFT ? -0.1f : 0.1f;
        float fistX = arm == HumanoidArm.LEFT ? 1f : -1f;
        ps.pushPose();
        ps.translate(fist.x, fist.y, fist.z);
        // Arm's +Y (shoulder to fist) along fdir, its front (-Z) towards the top of the view.
        Vector3f y = new Vector3f(fdir).normalize();
        Vector3f front = new Vector3f(UP).sub(new Vector3f(y).mul(UP.dot(y))).normalize();
        Vector3f z = new Vector3f(front).negate();
        Vector3f x = new Vector3f(y).cross(z).normalize();
        Compat.rotate(ps, new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)));
        ps.translate(-fistX / 16f, -10f / 16f, 0);
        Compat.rotate(ps, Axis.ZP, -zRot);
        ps.translate(-init.x() / 16f, -init.y() / 16f, -init.z() / 16f);
        hands.render(ps, arm);
        ps.popPose();
    }

    /** Rotation that turns a prop's +Z to {@code forward} and its -Y towards {@code up}. */
    private static Quaternionf frame(Vector3f forward, Vector3f up) {
        Vector3f z = new Vector3f(forward).normalize();
        Vector3f u = new Vector3f(up).sub(new Vector3f(z).mul(up.dot(z))).normalize();
        Vector3f y = new Vector3f(u).negate();
        Vector3f x = new Vector3f(y).cross(z).normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }

    private static Vector3f dir(float x, float y, float z) {
        return new Vector3f(x, y, z).normalize();
    }

    private static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
