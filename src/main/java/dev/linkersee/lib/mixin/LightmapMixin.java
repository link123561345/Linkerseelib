package dev.linkersee.lib.mixin;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Linkerseelib;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Scaling the lightmap changes block light without rebuilding chunks.
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void linkerseelib$flicker(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        float amount = Linkerseelib.mixer().value(Channel.LIGHT_FLICKER);
        // Without the needsUpdate check the factor would compound across frames.
        if (amount <= 0 || !state.needsUpdate) return;
        double t = System.nanoTime() * 1e-9;
        state.blockFactor *= 1 + (float) (Math.sin(t * 9) * Math.sin(t * 2.3)) * 0.5f * amount;
    }
}
