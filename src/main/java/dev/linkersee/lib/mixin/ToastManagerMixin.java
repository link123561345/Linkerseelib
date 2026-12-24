package dev.linkersee.lib.mixin;

import dev.linkersee.lib.Cinematic;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Pop-ups wait until the shot is over.
@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void linkerseelib$hold(CallbackInfo ci) {
        if (Cinematic.playing()) ci.cancel();
    }
}
