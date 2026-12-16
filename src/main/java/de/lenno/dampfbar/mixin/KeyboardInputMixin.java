package de.lenno.dampfbar.mixin;

import de.lenno.dampfbar.DampfBarClient;
import de.lenno.dampfbar.Smokers;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sitting with the hookah: no walking, jumping or sneaking until it is put out. In a nicotine shock: slow. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {

    @Inject(method = "tick", at = @At("TAIL"))
    private void dampfbar$sit(CallbackInfo ci) {
        if (Smokers.local().sit(DampfBarClient.now()) > 0) {
            this.keyPresses = Input.EMPTY;
            this.moveVector = Vec2.ZERO;
        } else if (de.lenno.dampfbar.Nicotine.shocked(DampfBarClient.now())) {
            // Nicotine shock: wobbly legs, slow and no sprinting.
            Input k = this.keyPresses;
            this.keyPresses = new Input(k.forward(), k.backward(), k.left(), k.right(), k.jump(), k.shift(), false);
            this.moveVector = this.moveVector.scale(0.5f);
        }
    }
}
