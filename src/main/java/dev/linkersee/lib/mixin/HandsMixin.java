package dev.linkersee.lib.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.linkersee.lib.Cinematic;
import dev.linkersee.lib.HeldAnimations;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandsMixin {
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void linkerseelib$noHands(CallbackInfo ci) {
        if (Cinematic.playing()) ci.cancel();
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void linkerseelib$move(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partial,
            float pitch, InteractionHand hand, float attack, ItemStack item, float lowered, PoseStack pose,
            SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        HeldAnimations.apply(pose, item, hand, partial);
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void linkerseelib$restore(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partial,
            float pitch, InteractionHand hand, float attack, ItemStack item, float lowered, PoseStack pose,
            SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
