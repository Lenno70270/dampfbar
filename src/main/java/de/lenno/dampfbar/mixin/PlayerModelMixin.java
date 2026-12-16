package de.lenno.dampfbar.mixin;

import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.render.PoseData;
import de.lenno.dampfbar.render.Aim;
import de.lenno.dampfbar.render.Props;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves the arms: the off hand holds the thing by the side and brings it to the mouth; while
 * lighting, the main hand comes up with the lighter and cups in front of the face.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void dampfbar$arms(AvatarRenderState state, CallbackInfo ci) {
        SmokeState.Pose p = state.getData(PoseData.KEY);
        if (p == null) return;
        PlayerModel m = (PlayerModel) (Object) this;
        boolean offLeft = state.mainArm == HumanoidArm.RIGHT;
        ModelPart off = offLeft ? m.leftArm : m.rightArm;
        ModelPart main = offLeft ? m.rightArm : m.leftArm;
        float s = offLeft ? 1f : -1f; // side of the off arm
        float hx = Math.clamp(m.head.xRot, -1.0f, 1.2f);
        float hy = Math.clamp(m.head.yRot, -0.8f, 0.8f);

        if (p.sit() > 0) {
            // Cross-legged: thighs forward and turned in so the shins cross; one leg a little
            // higher so they do not cut through each other. Main hand rests on the knee.
            float k = p.sit();
            m.rightLeg.xRot = Mth.lerp(k, m.rightLeg.xRot, -1.45f);
            m.rightLeg.yRot = Mth.lerp(k, m.rightLeg.yRot, -0.55f);
            m.rightLeg.zRot = Mth.lerp(k, m.rightLeg.zRot, 0f);
            m.leftLeg.xRot = Mth.lerp(k, m.leftLeg.xRot, -1.45f);
            m.leftLeg.yRot = Mth.lerp(k, m.leftLeg.yRot, 0.55f);
            m.leftLeg.zRot = Mth.lerp(k, m.leftLeg.zRot, 0f);
            m.leftLeg.y -= 0.7f * k;
            m.leftLeg.z += 0.2f * k;
            if (p.mainRaise() == 0) {
                main.xRot = Mth.lerp(k, main.xRot, -0.62f);
                main.yRot = Mth.lerp(k, main.yRot, -s * 0.1f);
                main.zRot = Mth.lerp(k, main.zRot, 0f);
            }
        }
        boolean corner = p.item() != null && p.corner() >= 1f;
        if ((p.item() != null && !(corner && p.offRaise() == 0)) || p.flick() > 0) {
            // Held by the side, forearm a little forward; keeps a bit of the walking swing.
            float ix = Mth.lerp(0.65f, off.xRot, -0.62f);
            float iy = Mth.lerp(0.65f, off.yRot, -s * 0.12f);
            float iz = Mth.lerp(0.65f, off.zRot, s * -0.04f);
            // At the mouth: hand in front of the face, following where the head looks.
            float mx = -1.25f + hx * 0.65f;
            float my = -s * 0.22f + hy * 0.7f;
            float r = p.offRaise();
            off.xRot = Mth.lerp(r, ix, mx);
            off.yRot = Mth.lerp(r, iy, my);
            off.zRot = Mth.lerp(r, iz, 0f);
            if (p.flick() > 0) {
                off.xRot = Mth.lerp(p.flick(), off.xRot, -1.25f);
                off.zRot += s * -0.35f * p.flick();
            }
        }
        if (p.reach() > 0) {
            // Handing it over (or just taking it): the arm goes out in front.
            float r = p.reach();
            off.xRot = Mth.lerp(r, off.xRot, -1.4f + hx * 0.4f);
            off.yRot = Mth.lerp(r, off.yRot, -s * 0.18f);
            off.zRot = Mth.lerp(r, off.zRot, 0f);
        }
        if (p.mainRaise() > 0) {
            float r = p.mainRaise();
            float lx = -1.15f + hx * 0.65f;
            float ly = s * 0.32f + hy * 0.7f;
            main.xRot = Mth.lerp(r, main.xRot, lx);
            main.yRot = Mth.lerp(r, main.yRot, ly);
            main.zRot = Mth.lerp(r, main.zRot, 0f);
        }
        // The fingers go exactly to where the thing is drawn (same ramp as in PropLayer).
        if (p.item() != null && p.offRaise() > 0.2f && Aim.mouthWeight(p) > 0f) {
            Matrix4f mouth = Aim.of(m.head).mul(Aim.inMouth(p.item(), offLeft));
            Vector3f g = Props.gripPoint(p.item());
            Vector3f target = mouth.transformPosition(new Vector3f(g).div(16f)).mul(16f);
            Aim.reach(off, Props.handPoint(p.item(), offLeft), target, Aim.ramp(p.offRaise(), 0.2f, 0.8f));
        }
        if (p.dizzy() > 0) {
            // Nicotine shock: the main hand goes to the forehead, head and body sway.
            float d = p.dizzy();
            double t = de.lenno.dampfbar.DampfBarClient.now();
            float sway = (float) Math.sin(t / 420.0) * 0.12f * d;
            m.head.zRot += sway + (float) Math.sin(t / 170.0) * 0.03f * d;
            // the head hangs a little, whichever way they looked (keeps the hand on the brow)
            m.head.xRot = Mth.lerp(d * 0.8f, m.head.xRot, 0.32f);
            // Palm on the forehead, a little to the main hand's side.
            boolean mainLeft = !offLeft;
            Vector3f palm = new Vector3f(mainLeft ? 1f : -1f, 10.2f, -1.2f);
            Vector3f brow = Aim.of(m.head).transformPosition(new Vector3f((mainLeft ? 1.2f : -1.2f) / 16f, -6.2f / 16f, -5.0f / 16f)).mul(16f);
            Aim.reach(main, palm, brow, d);
        }
        if (p.lighter() && p.mainRaise() > 0.2f && p.item() != null) {
            Vector3f target = Aim.of(m.head).mul(Aim.lighterAtTip(p.item(), p.burn(), offLeft))
                    .getTranslation(new Vector3f()).mul(16f);
            Vector3f hand = Props.lighterInHand(!offLeft).getTranslation(new Vector3f()).mul(16f);
            Aim.reach(main, hand, target, Aim.ramp(p.mainRaise(), 0.2f, 0.8f));
        }
    }
}
