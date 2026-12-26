package dev.linkersee.lib.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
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

    // Wrapping the whole method keeps push and pop paired even when another mod cancels or replaces the hand.
    @WrapMethod(method = "submitArmWithItem")
    private void linkerseelib$move(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partial,
            float pitch, InteractionHand hand, float attack, ItemStack item, float lowered, PoseStack pose,
            SubmitNodeCollector collector, int light, Operation<Void> original) {
        // Items nobody animated are left entirely alone.
        if (!HeldAnimations.animates(item)) {
            original.call(player, state, partial, pitch, hand, attack, item, lowered, pose, collector, light);
            return;
        }
        pose.pushPose();
        try {
            HeldAnimations.apply(pose, item, hand, partial);
            original.call(player, state, partial, pitch, hand, attack, item, lowered, pose, collector, light);
        } finally {
            pose.popPose();
        }
    }
}
