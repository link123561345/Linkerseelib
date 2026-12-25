package dev.linkersee.blackhole.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A sheet of notes to read, or a tape recorder to play, each with its own number. */
public final class NoteBlock extends FacingBlock implements EntityBlock {
    public static final IntegerProperty NUMBER = IntegerProperty.create("number", 0, 7);

    private final boolean tape;

    private NoteBlock(Properties properties, boolean tape) {
        super(properties);
        this.tape = tape;
        registerDefaultState(defaultBlockState().setValue(NUMBER, 0));
    }

    static NoteBlock paper(Properties properties) {
        return new NoteBlock(properties, false);
    }

    static NoteBlock recorder(Properties properties) {
        return new NoteBlock(properties, true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NUMBER);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabData(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return box(2, 0, 2, 14, tape ? 6 : 2, 14);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        int number = state.getValue(NUMBER);
        if (tape) {
            LabStory.playTape(server, pos, number);
        } else {
            int code = level.getBlockEntity(pos) instanceof LabData data ? data.code() : 0;
            LabStory.showNote(server, number, code);
        }
        return InteractionResult.SUCCESS;
    }
}
