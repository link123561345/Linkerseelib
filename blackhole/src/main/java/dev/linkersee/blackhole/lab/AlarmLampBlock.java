package dev.linkersee.blackhole.lab;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The red lamp of the corridors. During an alarm the terminal makes it flash. */
public final class AlarmLampBlock extends Block {
    public static final BooleanProperty ALARM = BooleanProperty.create("alarm");

    AlarmLampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ALARM, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ALARM);
    }
}
