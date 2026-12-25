package dev.linkersee.lib;

import dev.linkersee.lib.mixin.EntityAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Tears the top layer of natural ground off a disc of land and drags it to a point in the sky, from the middle
 * outwards. The blocks are gone for good. Only soil, sand, gravel, snow, leaves and plants are taken.
 */
public final class Uproot {
    private static final int FLIGHT_TICKS = 100;
    // Every flying block is an entity to simulate, send and draw: one column in this many gets one, up to a limit.
    private static final int SHOWN_EVERY = 4;
    private static final int MAX_FLYING = 160;

    private final ServerLevel level;
    private final Vec3 target;
    private final List<BlockPos> columns = new ArrayList<>();
    private final List<Flying> flying = new ArrayList<>();
    private final int perTick;
    private int next;

    private record Flying(FallingBlockEntity block, int born) {
    }

    private int age;

    public Uproot(ServerLevel level, BlockPos centre, Vec3 target, int radius, int ticks) {
        this.level = level;
        this.target = target;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) columns.add(centre.offset(dx, 0, dz));
            }
        }
        // A ragged front reads as tearing; a clean circle reads as a tool.
        var random = level.getRandom();
        var order = new java.util.IdentityHashMap<BlockPos, Double>();
        for (BlockPos at : columns) order.put(at, Math.sqrt(at.distSqr(centre)) + random.nextDouble() * 5);
        columns.sort(java.util.Comparator.comparingDouble(order::get));
        perTick = Math.max(1, columns.size() / Math.max(1, ticks));
    }

    /** Returns false once nothing is left in the air. */
    public boolean tick() {
        age++;
        for (int i = 0; i < perTick && next < columns.size(); i++) lift(columns.get(next++));
        flying.removeIf(this::fly);
        return next < columns.size() || !flying.isEmpty();
    }

    /** Removes whatever is still in the air. */
    public void cancel() {
        flying.forEach(f -> f.block().discard());
        flying.clear();
        next = columns.size();
    }

    private void lift(BlockPos column) {
        if (!level.hasChunkAt(column)) return;
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()) - 1;
        BlockPos pos = new BlockPos(column.getX(), top, column.getZ());
        BlockState state = level.getBlockState(pos);
        // Grass tufts and flowers simply vanish; the ground under them is what flies.
        for (int i = 0; i < 2 && state.canBeReplaced() && state.getFluidState().isEmpty() && !state.isAir(); i++) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            pos = pos.below();
            state = level.getBlockState(pos);
        }
        if (!natural(state) || !level.getBlockState(pos.above()).isAir()) return;
        if (next % SHOWN_EVERY != 0 || flying.size() >= MAX_FLYING) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            return;
        }
        var block = FallingBlockEntity.fall(level, pos, state);
        block.disableDrop();
        block.setNoGravity(true);
        var random = level.getRandom();
        block.setDeltaMovement((random.nextDouble() - 0.5) * 0.1, 0.25 + random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.1);
        ((EntityAccess) block).linkerseelib$markHurt();
        flying.add(new Flying(block, age));
    }

    private static boolean natural(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.GRASS_BLOCKS) || state.is(BlockTags.SAND)
                || state.is(BlockTags.SNOW) || state.is(BlockTags.LEAVES) || state.is(Blocks.GRAVEL);
    }

    private boolean fly(Flying f) {
        var block = f.block();
        Vec3 to = target.subtract(block.position());
        double distance = to.length();
        if (block.isRemoved() || distance < 5 || age - f.born() > FLIGHT_TICKS) {
            block.discard();
            return true;
        }
        if ((age - f.born()) % 4 == 0) {
            Vec3 around = new Vec3(-to.z, 0, to.x).normalize().scale(0.12);
            Vec3 motion = block.getDeltaMovement().scale(0.8).add(to.scale(0.22 / distance)).add(around);
            block.setDeltaMovement(motion);
            ((EntityAccess) block).linkerseelib$markHurt();
        }
        return false;
    }
}
