package dev.linkersee.blackhole;

import dev.linkersee.lib.Uproot;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The server's half of the ending: an enormous hole opens in the sky, takes the top layer of the ground beneath
 * it and bursts. The timings match the camera in {@link FinaleShot}.
 */
public final class Finale {
    static final int LENGTH = 300;
    static final int HOLE_AT = 30;
    static final double HOLE_HEIGHT = 42;
    /** Who sees the ending: everyone this close to the last server to fall. */
    static final double RANGE = 500;
    /** Further than this from the hatch the land there is not on the viewer's screen. */
    static final double NEAR = 96;

    private static final int HOLE_LIFE = 200;
    private static final int PULL_AT = 75;
    private static final int PULL_TICKS = 110;
    private static final int PULL_RADIUS = 18;
    private static final List<Finale> RUNNING = new ArrayList<>();

    private final ServerLevel level;
    private final BlockPos ground;
    private Uproot uproot;
    private int age;

    private Finale(ServerLevel level, BlockPos ground) {
        this.level = level;
        this.ground = ground;
    }

    public static void start(ServerLevel level, BlockPos above, BlockPos lastServer) {
        // The last server may be far from the hatch: its ground has to be there to be measured.
        level.getChunk((above.getX() + 4) >> 4, (above.getZ() + 4) >> 4);
        // Read a few blocks aside, clear of the hatch itself.
        int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, above.getX() + 4, above.getZ() + 4);
        var ground = new BlockPos(above.getX(), height, above.getZ());
        RUNNING.add(new Finale(level, ground));
        for (ServerPlayer player : PlayerLookup.level(level)) {
            if (player.position().distanceTo(Vec3.atCenterOf(lastServer)) > RANGE) continue;
            boolean distant = Math.hypot(player.getX() - ground.getX() - 0.5, player.getZ() - ground.getZ() - 0.5) > NEAR;
            // The player cannot steer while watching, so nothing may hurt them.
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, LENGTH + 40, 4, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, LENGTH + 40, 0, false, false));
            if (ServerPlayNetworking.canSend(player, FinaleSync.TYPE)) ServerPlayNetworking.send(player,
                    new FinaleSync(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, distant));
        }
    }

    static void tick(ServerLevel world) {
        RUNNING.removeIf(finale -> finale.level == world && !finale.step());
    }

    static void cancel() {
        RUNNING.forEach(finale -> {
            if (finale.uproot != null) finale.uproot.cancel();
        });
        RUNNING.clear();
    }

    private boolean step() {
        age++;
        var sky = new Vec3(ground.getX() + 0.5, ground.getY() + HOLE_HEIGHT, ground.getZ() + 0.5);
        if (age == HOLE_AT) BlackHoleMod.spawnSky(level, sky, 4.5f, HOLE_LIFE);
        if (age == PULL_AT) uproot = new Uproot(level, ground, sky, PULL_RADIUS, PULL_TICKS);
        boolean airborne = uproot != null && uproot.tick();
        return age < LENGTH || airborne;
    }
}
