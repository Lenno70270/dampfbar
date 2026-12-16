package de.lenno.dampfbar.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lenno.dampfbar.render.FirstPerson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First-person hands while smoking (26.3); the layout is in {@link FirstPerson}. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {

    @Shadow
    private void renderPlayerHand(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords,
                                  HumanoidArm arm, PlayerRenderState playerState) {
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void dampfbar$hands(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks,
                                float xRot, InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight,
                                PoseStack ps, SubmitNodeCollector c, int light, CallbackInfo ci) {
        AvatarRenderState avatar = playerState.avatarRenderState;
        if (avatar == null || state.isScoping) return;
        AvatarRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(avatar);
        FirstPerson.Hands hands = new FirstPerson.Hands() {
            @Override
            public ModelPart part(HumanoidArm arm) {
                return arm == HumanoidArm.LEFT ? renderer.getModel().leftArm : renderer.getModel().rightArm;
            }

            @Override
            public void render(PoseStack p, HumanoidArm arm) {
                renderPlayerHand(p, c, light, arm, playerState);
            }
        };
        if (FirstPerson.draw(hand, avatar.mainArm, avatar.isInvisible, ps, c, light, hands)) ci.cancel();
    }
}
