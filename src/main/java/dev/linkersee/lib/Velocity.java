package dev.linkersee.lib;

import dev.linkersee.lib.mixin.EntityAccess;
import net.minecraft.world.entity.Entity;

/** A velocity set by the server reaches the clients only when the entity is marked. */
public final class Velocity {
    private Velocity() {
    }

    public static void changed(Entity entity) {
        ((EntityAccess) entity).linkerseelib$markHurt();
    }
}
