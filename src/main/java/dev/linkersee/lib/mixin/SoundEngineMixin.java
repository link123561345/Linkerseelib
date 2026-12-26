package dev.linkersee.lib.mixin;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Linkerseelib;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

// There is no API for muffling the world without touching the player's volume settings.
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F",
            at = @At("RETURN"))
    private float linkerseelib$muffle(float original, SoundInstance sound) {
        float muffle = Linkerseelib.mixer().value(Channel.MUFFLE);
        // Mod sounds are what the player hears inside their own head, so they stay clear.
        if (muffle <= 0 || sound.getSource() == SoundSource.UI
                || !sound.getIdentifier().getNamespace().equals("minecraft")) return original;
        return original * (1 - muffle);
    }
}
