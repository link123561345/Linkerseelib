package dev.linkersee.blackhole.lab;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A piece of furniture smaller than a block. The box is given for FACING north and turns for east and west. */
final class ShapedBlock extends FacingBlock {
    private final VoxelShape along;
    private final VoxelShape across;

    private ShapedBlock(Properties properties, double x0, double y0, double z0, double x1, double y1, double z1) {
        super(properties);
        this.along = Block.box(x0, y0, z0, x1, y1, z1);
        this.across = Block.box(z0, y0, x0, z1, y1, x1);
    }

    static Function<Properties, Block> of(double x0, double y0, double z0, double x1, double y1, double z1) {
        return properties -> new ShapedBlock(properties, x0, y0, z0, x1, y1, z1);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? along : across;
    }
}
