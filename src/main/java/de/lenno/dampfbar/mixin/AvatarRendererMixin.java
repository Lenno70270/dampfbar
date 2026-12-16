package de.lenno.dampfbar.mixin;

import de.lenno.dampfbar.DampfBarClient;
import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.Smokers;
import de.lenno.dampfbar.render.PoseData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands each player's smoking pose to the model, and keeps the off hand free while smoking. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void dampfbar$pose(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
        SmokeState s = Smokers.peek(entity.getUUID());
        SmokeState.Pose pose = s == null ? null : s.pose(DampfBarClient.now());
        if (pose == null || !pose.visible()) {
            state.setData(PoseData.KEY, null);
            return;
        }
        state.setData(PoseData.KEY, pose);
        if (pose.sit() > 0) {
            // Sitting: the body stays turned to the hookah, only the head looks around.
            float body = s.anchored ? s.anchorYaw : state.bodyRot;
            float head = Mth.rotLerp(partialTicks, entity.yHeadRotO, entity.yHeadRot);
            state.bodyRot = body;
            state.yRot = Math.clamp(Mth.wrapDegrees(head - body), -85f, 85f);
            if (state.nameTagAttachment != null) {
                state.nameTagAttachment = state.nameTagAttachment.add(0, -SmokeState.SIT_DROP * pose.sit(), 0);
            }
        }
        HumanoidArm off = state.mainArm.getOpposite();
        if (pose.item() != null) clear(state, off);
        if (pose.lighter()) clear(state, state.mainArm);
    }

    /** Sitting: the whole model goes down (the legs fold forward in {@link PlayerModelMixin}). */
    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("HEAD"))
    private void dampfbar$sitDown(AvatarRenderState state, PoseStack ps, float bodyRot, float scale, CallbackInfo ci) {
        SmokeState.Pose pose = state.getData(PoseData.KEY);
        if (pose != null && pose.sit() > 0) ps.translate(0, -SmokeState.SIT_DROP * pose.sit(), 0);
    }

    private static void clear(AvatarRenderState state, HumanoidArm arm) {
        if (arm == HumanoidArm.LEFT) {
            state.leftHandItemState.clear();
            state.leftHandItemStack = ItemStack.EMPTY;
            state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        } else {
            state.rightHandItemState.clear();
            state.rightHandItemStack = ItemStack.EMPTY;
            state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        }
    }
}
