package de.lenno.dampfbar.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.compat.Compat;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Draws what a player smokes (and the lighter; the hookah on the ground is {@link Hookahs}) in third person. */
public class PropLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public PropLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector c, int light, AvatarRenderState state, float yRot, float xRot) {
        SmokeState.Pose pose = state.getData(PoseData.KEY);
        if (pose == null || state.isInvisible) return;
        HumanoidArm off = state.mainArm.getOpposite();
        PlayerModel model = getParentModel();
        if (pose.item() != null) {
            ps.pushPose();
            // Hand at the side, or (from about a third of the way up) in the mouth, placed from
            // the head so it always sits between the lips. In between it slides over.
            model.root().translateAndRotate(ps);
            Matrix4f inHand = Aim.of(off == HumanoidArm.LEFT ? model.leftArm : model.rightArm)
                    .mul(Props.restInHand(pose.item(), off == HumanoidArm.LEFT));
            Matrix4f inMouth = Aim.of(model.head).mul(Aim.inMouth(pose.item(), state.mainArm == HumanoidArm.RIGHT));
            Matrix4f placed = Aim.blend(inHand, inMouth, Aim.mouthWeight(pose));
            if (pose.corner() > 0) {
                Matrix4f corner = Aim.of(model.head).mul(Aim.inMouth(pose.item(), state.mainArm == HumanoidArm.RIGHT, true));
                placed = Aim.blend(placed, corner, Aim.ramp(pose.corner(), 0f, 1f));
            }
            apply(ps, placed);
            Props.submit(pose.item(), pose, ps, c, light);
            Vector3f tip = Props.tip(pose.item(), pose.burn());
            if (tip != null) Tips.tip(state.id, ps, tip);
            if (pose.item() == de.lenno.dampfbar.Smokable.SHISHA) Tips.hoseEnd(state.id, ps, Props.hoseEnd());
            ps.popPose();
        }
        if (pose.lighter()) {
            ps.pushPose();
            model.root().translateAndRotate(ps);
            boolean left = state.mainArm == HumanoidArm.LEFT;
            Matrix4f inHand = Aim.of(left ? model.leftArm : model.rightArm).mul(Props.lighterInHand(left));
            float r = pose.item() == null ? 0f : Aim.ramp(pose.mainRaise(), 0.2f, 0.8f);
            apply(ps, r <= 0 ? inHand : Aim.blend(inHand, Aim.of(model.head).mul(Aim.lighterAtTip(pose.item(), pose.burn(), state.mainArm == HumanoidArm.RIGHT)), r));
            Props.submitLighter(pose, ps, c, light);
            ps.popPose();
        }
    }

    private static void apply(PoseStack ps, Matrix4f matrix) {
        Vector3f translation = matrix.getTranslation(new Vector3f());
        Quaternionf rotation = matrix.getNormalizedRotation(new Quaternionf());
        ps.translate(translation.x, translation.y, translation.z);
        Compat.rotate(ps, rotation);
    }
}
