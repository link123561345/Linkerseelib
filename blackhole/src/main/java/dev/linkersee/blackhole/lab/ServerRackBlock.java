package dev.linkersee.blackhole.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * One rack of the data centre. While the experiment sleeps it is dark and locked, so the centre cannot be torn
 * down before there is anything to stop.
 */
final class ServerRackBlock extends FacingBlock {
    static final BooleanProperty LIT = BlockStateProperties.LIT;

    ServerRackBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(LIT) ? super.getDestroyProgress(state, player, level, pos) : 0;
    }
}
