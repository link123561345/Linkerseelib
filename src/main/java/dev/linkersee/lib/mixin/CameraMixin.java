package dev.linkersee.lib.mixin;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Cinematic;
import dev.linkersee.lib.Linkerseelib;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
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

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    private boolean detached;

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void linkerseelib$narrow(float partialTick, CallbackInfoReturnable<Float> cir) {
        Cinematic.Frame frame = Cinematic.frame(partialTick);
        if (frame != null) {
            cir.setReturnValue(frame.fov());
            return;
        }
        float amount = Linkerseelib.mixer().value(Channel.FOV_NARROWING, partialTick);
        if (amount > 0) cir.setReturnValue(cir.getReturnValueF() * (1 - amount));
    }

    @Inject(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void linkerseelib$shake(DeltaTracker delta, CallbackInfo ci) {
        Cinematic.Frame frame = Cinematic.frame(delta.getGameTimeDeltaPartialTick(false));
        if (frame != null) {
            double t = System.nanoTime() * 1e-9;
            // A slow drift, like a camera held by a person, and a hard tremor when the script asks for one.
            float yaw = (float) (Math.sin(t * 0.9) * 0.22 + Math.sin(t * 2.3) * 0.08
                    + (Math.sin(t * 31) + Math.sin(t * 47)) * 0.7 * frame.shake());
            float pitch = (float) (Math.sin(t * 1.1) * 0.16 + Math.sin(t * 2.9) * 0.06
                    + (Math.sin(t * 37) + Math.sin(t * 53)) * 0.55 * frame.shake());
            setPosition(frame.position());
            setRotation(frame.yaw() + yaw, frame.pitch() + pitch);
            // The player's own body is drawn once the camera has left their head.
            var self = Minecraft.getInstance().player;
            detached = self != null && self.getEyePosition().distanceToSqr(frame.position()) > 2.5;
            return;
        }
        float amount = Linkerseelib.mixer().value(Channel.SHAKE);
        if (amount <= 0) return;
        // Two unrelated frequencies keep the tremor from reading as a loop.
        double t = System.nanoTime() * 1e-9;
        float yaw = (float) (Math.sin(t * 11.3) + Math.sin(t * 17.9)) * 0.12f * amount;
        float pitch = (float) (Math.sin(t * 13.7) + Math.sin(t * 7.1)) * 0.09f * amount;
        setRotation(yRot() + yaw, xRot() + pitch);
    }
}
