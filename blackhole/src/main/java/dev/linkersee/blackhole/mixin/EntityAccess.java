package dev.linkersee.blackhole.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// Without this a player's own client never learns about the new velocity.
@Mixin(Entity.class)
public interface EntityAccess {
    @Invoker("markHurt")
    void blackhole$markHurt();
}
