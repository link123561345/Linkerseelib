package dev.linkersee.lib.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// A velocity set by hand reaches clients only when the entity is marked.
@Mixin(Entity.class)
public interface EntityAccess {
    @Invoker("markHurt")
    void linkerseelib$markHurt();
}
