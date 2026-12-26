package dev.linkersee.lib.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.linkersee.lib.PostEffects;
import dev.linkersee.lib.WorldLayers;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;

// The only hook that adds post effects without replacing the ones the server or vanilla asked for.
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    /** The projection really used for the world, with view bobbing already in it. Wrapping stacks with other mods. */
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
    private GpuBufferSlice linkerseelib$captureProjection(ProjectionMatrixBuffer buffer, Matrix4f projection,
            Operation<GpuBufferSlice> original) {
        WorldLayers.projection(projection);
        return original.call(buffer, projection);
    }

    /** After the world and before the hand, so a weapon is drawn over its own fire. */
    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
    private void linkerseelib$layers(CallbackInfo ci) {
        WorldLayers.render((GameRenderer) (Object) this, this.resourcePool);
    }

    @ModifyVariable(method = "preparePostEffects", at = @At("HEAD"), argsOnly = true)
    private List<Identifier> linkerseelib$append(List<Identifier> requested) {
        return PostEffects.append(requested);
    }
}
