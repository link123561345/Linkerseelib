package dev.linkersee.lib.mixin;

import dev.linkersee.lib.Cinematic;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// During a shot the frame and the fade take the place of the whole interface, other mods' parts included.
@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void linkerseelib$frame(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (!Cinematic.playing()) return;
        Cinematic.overlay(graphics, delta.getGameTimeDeltaPartialTick(false));
        ci.cancel();
    }

    @Inject(method = {"extractDebugOverlay", "extractSavingIndicator", "extractDeferredSubtitles"}, at = @At("HEAD"),
            cancellable = true)
    private void linkerseelib$silence(CallbackInfo ci) {
        if (Cinematic.playing()) ci.cancel();
    }
}
