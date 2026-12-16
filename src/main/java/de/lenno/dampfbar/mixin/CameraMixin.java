package de.lenno.dampfbar.mixin;

import de.lenno.dampfbar.DampfBarClient;
import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.Smokers;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sitting with the hookah: the eyes go down with the body. Nicotine: the view sways. */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    private @Nullable Entity entity;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    public abstract Vec3 position();

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float xRot();

    // 26.x: alignWithEntity(float), 1.21.11: setup(Level, Entity, boolean, boolean, float).
    @Inject(method = {"alignWithEntity", "setup"}, at = @At("TAIL"))
    private void dampfbar$sit(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (entity == null || entity != mc.player) return;
        float sit = Smokers.local().sit(DampfBarClient.now());
        if (sit > 0) setPosition(position().add(0, -SmokeState.SIT_DROP * sit * mc.player.getScale(), 0));
        // Too much nicotine: the view sways (only the picture, not where you aim).
        long now = DampfBarClient.now();
        float dy = de.lenno.dampfbar.Nicotine.swayYaw(now), dx = de.lenno.dampfbar.Nicotine.swayPitch(now);
        if (dy != 0 || dx != 0) setRotation(yRot() + dy, Math.clamp(xRot() + dx, -90f, 90f));
    }
}
