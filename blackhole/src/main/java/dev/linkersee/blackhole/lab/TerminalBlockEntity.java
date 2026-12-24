package dev.linkersee.blackhole.lab;

import dev.linkersee.blackhole.BlackHoleMod;
import dev.linkersee.blackhole.Finale;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Runs the experiment: remembers which racks power it, keeps black holes forming while any of them stands, and
 * pays out when the last one falls.
 */
public final class TerminalBlockEntity extends BlockEntity {
    private static final int REACH = 48;
    private static final int LAB_HOLES = 3;

    private final List<BlockPos> racks = new ArrayList<>();
    private boolean running;
    private boolean finished;
    private int total;
    private int age;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(LabBlocks.TERMINAL_ENTITY, pos, state);
    }

    public void use(ServerPlayer player) {
        if (finished) {
            player.sendSystemMessage(Component.translatable("blackhole.terminal.done"));
            return;
        }
        if (running) {
            player.sendOverlayMessage(Component.translatable("blackhole.terminal.running", racks.size()));
            return;
        }
        var level = (ServerLevel) this.level;
        racks.clear();
        for (BlockPos at : BlockPos.betweenClosed(worldPosition.offset(-REACH, -6, -REACH), worldPosition.offset(REACH, 8, REACH))) {
            if (level.hasChunkAt(at) && level.getBlockState(at).is(LabBlocks.SERVER)) racks.add(at.immutable());
        }
        if (racks.isEmpty()) {
            player.sendSystemMessage(Component.translatable("blackhole.terminal.nolink"));
            return;
        }
        total = racks.size();
        running = true;
        age = 0;
        for (BlockPos at : racks) {
            level.setBlock(at, level.getBlockState(at).setValue(ServerRackBlock.LIT, true), 3);
        }
        level.setBlock(worldPosition, getBlockState().setValue(TerminalBlock.LIT, true), 3);
        player.sendSystemMessage(Component.translatable("blackhole.terminal.start"));
        player.sendSystemMessage(Component.translatable("blackhole.terminal.hint"));
        play(SoundEvents.BEACON_ACTIVATE, 0.6f);
        // The night shift answers the alarm.
        LabMobs.spawn(level, LabMobs.SANITAR, worldPosition.offset(-5, 0, -11));
        LabMobs.spawn(level, LabMobs.BURNER, worldPosition.offset(0, 0, 10));
        setChanged();
    }

    public int racksLeft() {
        return racks.size();
    }

    void tick() {
        if (!running) return;
        var level = (ServerLevel) this.level;
        age++;
        if (age % 10 == 0) {
            int before = racks.size();
            racks.removeIf(at -> level.hasChunkAt(at) && !level.getBlockState(at).is(LabBlocks.SERVER));
            if (racks.size() != before) setChanged();
            if (racks.isEmpty()) {
                finish(level);
                return;
            }
            for (ServerPlayer player : nearby(level)) {
                player.sendOverlayMessage(Component.translatable("blackhole.servers", racks.size(), total));
            }
        }
        // The first hole forms shortly after the start, then one every few seconds up to the limit.
        if (age % 90 == 30 && !nearby(level).isEmpty() && BlackHoleMod.holesNear(level, worldPosition, REACH) < LAB_HOLES) {
            spawnHole(level);
        }
    }

    /** Somewhere in the laboratory with room around it, and not on top of anyone. */
    private void spawnHole(ServerLevel level) {
        var random = level.getRandom();
        // The first one opens over the middle of the hall, where whoever pressed the key can watch it ignite.
        if (age < 90) {
            BlockPos stage = worldPosition.offset(0, 0, -8);
            if (roomy(level, stage)) {
                BlackHoleMod.spawn(level, Vec3.atCenterOf(stage).add(0, 1.3, 0), 0.85f, 600, false);
                return;
            }
        }
        for (int attempt = 0; attempt < 200; attempt++) {
            BlockPos at = worldPosition.offset(random.nextInt(29) - 14, 0, random.nextInt(29) - 14);
            if (!roomy(level, at)) continue;
            Vec3 centre = new Vec3(at.getX() + 0.5, at.getY() + 1.8, at.getZ() + 0.5);
            if (level.players().stream().anyMatch(p -> p.position().distanceTo(centre) < 5)) continue;
            BlackHoleMod.spawn(level, centre, 0.7f + random.nextFloat() * 0.2f, 360 + random.nextInt(200), false);
            return;
        }
    }

    private static boolean roomy(ServerLevel level, BlockPos at) {
        if (level.getBlockState(at.below()).isAir()) return false;
        for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) {
            if (!level.getBlockState(near).getCollisionShape(level, near).isEmpty()) return false;
        }
        return true;
    }

    private void finish(ServerLevel level) {
        running = false;
        finished = true;
        level.setBlock(worldPosition, getBlockState().setValue(TerminalBlock.LIT, false), 3);
        BlackHoleMod.removeNear(level, worldPosition, REACH + 16);
        // The hatch is straight behind the terminal; the sky above it is where the rest happens.
        Finale.start(level, worldPosition.offset(0, 0, -19));
        play(SoundEvents.BEACON_DEACTIVATE, 0.5f);
        var advancement = level.getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("blackhole", "new_world"));
        for (ServerPlayer player : nearby(level)) {
            player.sendSystemMessage(Component.translatable("blackhole.won"));
            if (advancement != null) player.getAdvancements().award(advancement, "done");
            var reward = new ItemStack(LabBlocks.ARTIFACT);
            if (!player.getInventory().add(reward)) player.getInventory().placeItemBackInInventory(reward, Prediction.SERVER_ONLY);
        }
        setChanged();
    }

    private List<ServerPlayer> nearby(ServerLevel level) {
        var box = new AABB(worldPosition).inflate(REACH, 24, REACH);
        return level.players().stream().filter(p -> !p.isSpectator() && box.contains(p.position())).toList();
    }

    private void play(SoundEvent sound, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 3, pitch);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("running", running);
        output.putBoolean("finished", finished);
        output.putInt("total", total);
        output.putIntArray("racks", racks.stream().flatMapToInt(p -> java.util.stream.IntStream.of(p.getX(), p.getY(), p.getZ())).toArray());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        running = input.getBooleanOr("running", false);
        finished = input.getBooleanOr("finished", false);
        total = input.getIntOr("total", 0);
        racks.clear();
        int[] saved = input.getIntArray("racks").orElse(new int[0]);
        for (int i = 0; i + 2 < saved.length; i += 3) racks.add(new BlockPos(saved[i], saved[i + 1], saved[i + 2]));
    }
}
