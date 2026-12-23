package dev.linkersee.blackhole.mixin;

import com.mojang.math.Transformation;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccess {
    @Invoker("setTransformation")
    void blackhole$setTransformation(Transformation transformation);

    @Invoker("setTransformationInterpolationDuration")
    void blackhole$setDuration(int ticks);

    @Invoker("setTransformationInterpolationDelay")
    void blackhole$setDelay(int ticks);
}
