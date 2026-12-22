package dev.linkersee.lib.mixin;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Linkerseelib;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Fabric API has no event for FOV or camera rotation.
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float xRot();

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void linkerseelib$narrow(float partialTick, CallbackInfoReturnable<Float> cir) {
        float amount = Linkerseelib.mixer().value(Channel.FOV_NARROWING, partialTick);
        if (amount > 0) cir.setReturnValue(cir.getReturnValueF() * (1 - amount));
    }

    @Inject(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void linkerseelib$shake(DeltaTracker delta, CallbackInfo ci) {
        float amount = Linkerseelib.mixer().value(Channel.SHAKE);
        if (amount <= 0) return;
        // Two unrelated frequencies keep the tremor from reading as a loop.
        double t = System.nanoTime() * 1e-9;
        float yaw = (float) (Math.sin(t * 11.3) + Math.sin(t * 17.9)) * 0.12f * amount;
        float pitch = (float) (Math.sin(t * 13.7) + Math.sin(t * 7.1)) * 0.09f * amount;
        setRotation(yRot() + yaw, xRot() + pitch);
    }
}
