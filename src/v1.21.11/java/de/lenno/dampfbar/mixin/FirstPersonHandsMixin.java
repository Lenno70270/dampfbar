package de.lenno.dampfbar.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lenno.dampfbar.render.FirstPerson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First-person hands while smoking (26.1.2); the layout is in {@link FirstPerson}. */
@Mixin(ItemInHandRenderer.class)
public abstract class FirstPersonHandsMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void dampfbar$hands(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand, float attack,
                                ItemStack itemStack, float inverseArmHeight, PoseStack ps, SubmitNodeCollector c, int light,
                                CallbackInfo ci) {
        if (player.isScoping()) return;
        AvatarRenderer<AbstractClientPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        Identifier skin = player.getSkin().body().texturePath();
        FirstPerson.Hands hands = new FirstPerson.Hands() {
            @Override
            public ModelPart part(HumanoidArm arm) {
                return arm == HumanoidArm.LEFT ? renderer.getModel().leftArm : renderer.getModel().rightArm;
            }

            @Override
            public void render(PoseStack p, HumanoidArm arm) {
                if (arm == HumanoidArm.RIGHT) {
                    renderer.renderRightHand(p, c, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
                } else {
                    renderer.renderLeftHand(p, c, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
                }
            }
        };
        if (FirstPerson.draw(hand, player.getMainArm(), player.isInvisible(), ps, c, light, hands)) ci.cancel();
    }
}
