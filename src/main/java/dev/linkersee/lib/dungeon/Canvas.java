package dev.linkersee.lib.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Draws one room in coordinates measured from its centre, turned by quarter turns, and only inside the box it
 * is allowed to touch (the chunk being generated).
 */
public final class Canvas {
    private final LevelAccessor level;
    private final BoundingBox clip;
    private final BlockPos centre;
    private final Rotation rotation;

    public Canvas(LevelAccessor level, BoundingBox clip, BlockPos centre, int turns) {
        this.level = level;
        this.clip = clip;
        this.centre = centre;
        this.rotation = Rotation.values()[turns & 3];
    }

    public LevelAccessor level() {
        return level;
    }

    /** The world position of a point of the room. */
    public static BlockPos at(BlockPos centre, int turns, int dx, int dy, int dz) {
        return switch (turns & 3) {
            case 1 -> centre.offset(-dz, dy, dx);
            case 2 -> centre.offset(-dx, dy, -dz);
            case 3 -> centre.offset(dz, dy, -dx);
            default -> centre.offset(dx, dy, dz);
        };
    }

    public BlockPos at(int dx, int dy, int dz) {
        return at(centre, rotation.ordinal(), dx, dy, dz);
    }

    /** Whether this pass is the one that may change the position. */
    public boolean owns(BlockPos pos) {
        return clip == null || clip.isInside(pos);
    }

    /** Sets a block; its facing turns with the room. */
    public void set(int dx, int dy, int dz, BlockState state) {
        BlockPos pos = at(dx, dy, dz);
        if (owns(pos)) level.setBlock(pos, state.rotate(rotation), Block.UPDATE_CLIENTS);
    }

    public void set(int dx, int dy, int dz, Block block) {
        set(dx, dy, dz, block.defaultBlockState());
    }

    /** A number 0..99 fixed by the place, the same in every pass. */
    public int roll(int dx, int dy, int dz) {
        BlockPos pos = at(dx, dy, dz);
        int h = pos.getX() * 73428767 ^ pos.getY() * 912931 ^ pos.getZ() * 42317861;
        h = (h ^ (h >>> 13)) * 0x5bd1e995;
        return Math.floorMod(h ^ (h >>> 15), 100);
    }
}
