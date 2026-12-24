package dev.linkersee.lib.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import dev.linkersee.lib.FlameRenderer;
import dev.linkersee.lib.PostEffects;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The only hook that adds post effects without replacing the ones the server or vanilla asked for.
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    /** The projection really used for the world, with view bobbing already in it. */
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
    private Matrix4f linkerseelib$captureProjection(Matrix4f projection) {
        FlameRenderer.PROJECTION.set(projection);
        return projection;
    }

    /** After the world and before the hand, so the weapon is drawn over its own fire. */
    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
    private void linkerseelib$fire(CallbackInfo ci) {
        FlameRenderer.render((GameRenderer) (Object) this, this.resourcePool);
    }

    @ModifyVariable(method = "preparePostEffects", at = @At("HEAD"), argsOnly = true)
    private List<Identifier> linkerseelib$append(List<Identifier> requested) {
        return PostEffects.append(requested);
    }
}
