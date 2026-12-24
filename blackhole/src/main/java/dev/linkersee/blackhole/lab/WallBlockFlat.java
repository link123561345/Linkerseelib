package dev.linkersee.blackhole.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Something mounted on the wall behind it; FACING points away from the wall. */
final class WallBlockFlat extends FacingBlock {
    WallBlockFlat(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> box(3, 2, 0, 13, 14, 4);
            case EAST -> box(0, 2, 3, 4, 14, 13);
            case WEST -> box(12, 2, 3, 16, 14, 13);
            default -> box(3, 2, 12, 13, 14, 16);
        };
    }
}
