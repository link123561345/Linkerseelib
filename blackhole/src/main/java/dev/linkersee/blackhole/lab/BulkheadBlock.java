package dev.linkersee.blackhole.lab;

import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A sealed doorway. It cannot be broken: it opens, all of it at once, to the right key card or the right code.
 */
public final class BulkheadBlock extends Block implements EntityBlock {
    public enum Lock implements StringRepresentable {
        BLUE, YELLOW, RED, CODE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Lock> LOCK = EnumProperty.create("lock", Lock.class);

    BulkheadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LOCK, Lock.BLUE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LOCK);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabData(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        Lock lock = state.getValue(LOCK);
        if (lock == Lock.CODE) {
            LabStory.askCode(server, pos);
        } else if (player.getInventory().countItem(LabGear.card(lock)) > 0 || player.isCreative()) {
            open((ServerLevel) level, pos);
        } else {
            player.sendOverlayMessage(Component.translatable("blackhole.locked." + lock.getSerializedName()));
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1, 0.6f);
        }
        return InteractionResult.SUCCESS;
    }

    /** Takes away every block of this doorway. */
    static void open(ServerLevel level, BlockPos from) {
        Lock lock = level.getBlockState(from).getValue(LOCK);
        var queue = new ArrayDeque<BlockPos>();
        queue.add(from);
        level.playSound(null, from, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.7f);
        // A doorway is nine blocks; the limit only guards against walls built of these by hand.
        int left = 64;
        while (!queue.isEmpty() && left > 0) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof BulkheadBlock) || state.getValue(LOCK) != lock) continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            left--;
            for (Direction direction : Direction.values()) queue.add(pos.relative(direction));
        }
    }
}
