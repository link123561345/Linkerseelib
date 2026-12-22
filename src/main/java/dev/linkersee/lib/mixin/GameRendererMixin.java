package dev.linkersee.lib.mixin;

import dev.linkersee.lib.PostEffects;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The only hook that adds post effects without replacing the ones the server or vanilla asked for.
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @ModifyVariable(method = "preparePostEffects", at = @At("HEAD"), argsOnly = true)
    private List<Identifier> linkerseelib$append(List<Identifier> requested) {
        return PostEffects.append(requested);
    }
}
