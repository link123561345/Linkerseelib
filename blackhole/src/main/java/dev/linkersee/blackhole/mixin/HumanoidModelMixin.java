package dev.linkersee.blackhole.mixin;

import dev.linkersee.blackhole.lab.LabMobs;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Seen from outside, anyone holding the incinerator carries it in both hands.
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Shadow
    @Final
    public ModelPart head;
    @Shadow
    @Final
    public ModelPart body;
    @Shadow
    @Final
    public ModelPart rightArm;
    @Shadow
    @Final
    public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void blackhole$twoHands(HumanoidRenderState state, CallbackInfo ci) {
        // Staff have their own poses, set after this.
        if (state.getMainHandItemStack().getItem() != LabMobs.INCINERATOR) return;
        float side = state.mainArm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
        ModelPart main = side > 0 ? rightArm : leftArm;
        ModelPart support = side > 0 ? leftArm : rightArm;
        boolean spraying = state.isUsingItem;
        float time = state.ageInTicks;
        float shake = spraying ? (float) Math.sin(time * 3.1f) * 0.035f : (float) Math.sin(time * 0.09f) * 0.025f;
        float aim = head.xRot * (spraying ? 1 : 0.5f);
        main.xRot = (spraying ? -1.35f : -0.85f) + aim + shake;
        main.yRot = -0.1f * side;
        support.xRot = (spraying ? -1.45f : -1.0f) + aim - shake;
        support.yRot = 0.7f * side;
        if (spraying) body.yRot = -0.18f * side;
    }
}
