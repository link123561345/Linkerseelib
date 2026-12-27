package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.BlockFinder;
import dev.linkersee.blackhole.BlackHoleMod;
import dev.linkersee.blackhole.Finale;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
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
    // A terminal placed by hand looks this far for its racks and plates; a built one is told where they are.
    private static final int SCAN = 48;
    private static final int REACH = 140;
    private static final int LAB_HOLES = 2;

    private final List<BlockPos> racks = new ArrayList<>();
    private final List<BlockPos> emitters = new ArrayList<>();
    private BlockPos hatch;
    private boolean running;
    private boolean finished;
    /** The rack that fell most recently: the ending is for those near it. */
    private BlockPos lastLost;
    private int total;
    private int age;
    // Ten minutes from the start to the critical phase.
    private static final int COUNTDOWN = 12000;
    private static final java.util.Set<TerminalBlockEntity> ALARMS =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private int left = COUNTDOWN;
    private final ServerBossEvent clock = new ServerBossEvent(java.util.UUID.randomUUID(), Component.empty(),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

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
        if (racks.isEmpty()) scan(level);
        if (racks.isEmpty()) {
            player.sendSystemMessage(Component.translatable("blackhole.terminal.nolink"));
            return;
        }
        total = racks.size();
        running = true;
        age = 0;
        // The halls are far apart: the terminal has to keep watch while its player is in the furthest one.
        keepLoaded(level, true);
        racks.forEach(at -> power(level, at));
        level.setBlock(worldPosition, getBlockState().setValue(TerminalBlock.LIT, true), 3);
        player.sendSystemMessage(Component.translatable("blackhole.terminal.start"));
        player.sendSystemMessage(Component.translatable("blackhole.terminal.hint"));
        play(SoundEvents.BEACON_ACTIVATE, 0.6f);
        // The night shift answers the alarm.
        LabMobs.spawn(level, LabMobs.SANITAR, worldPosition.offset(-6, 0, -12));
        LabMobs.spawn(level, LabMobs.BURNER, worldPosition.offset(6, 0, -12));
        // And the man in charge of it wakes.
        LabMobs.spawn(level, LabMobs.SCIENTIST, worldPosition.offset(0, 0, -6));
        left = COUNTDOWN;
        setChanged();
    }

    public int racksLeft() {
        return racks.size();
    }

    public boolean critical() {
        return left <= 0;
    }

    /** The running experiment whose alarm can be heard here, or null. */
    static TerminalBlockEntity alarmAt(ServerLevel level, BlockPos pos) {
        for (TerminalBlockEntity terminal : ALARMS) {
            if (terminal.level == level && terminal.running && !terminal.isRemoved()
                    && new AABB(terminal.worldPosition).inflate(REACH, 30, REACH).contains(Vec3.atCenterOf(pos))) {
                return terminal;
            }
        }
        return null;
    }

    /** Siren, flashing lamps and the clock. */
    private void alarm(ServerLevel level) {
        ALARMS.add(this);
        if (left > 0) left--;
        if (age % 10 != 0) return;
        var players = nearby(level);
        clock.setName(left > 0
                ? Component.translatable("blackhole.alarm.clock", String.format("%d:%02d", left / 1200, left / 20 % 60))
                : Component.translatable("blackhole.alarm.critical"));
        clock.setProgress(left / (float) COUNTDOWN);
        for (ServerPlayer player : java.util.List.copyOf(clock.getPlayers())) {
            if (!players.contains(player)) clock.removePlayer(player);
        }
        players.forEach(clock::addPlayer);
        boolean on = age / 10 % 2 == 0;
        for (ServerPlayer player : players) {
            flash(level, player.blockPosition(), on);
            if (age % 80 == 0) {
                level.playSound(null, player.blockPosition().above(4), LabGear.SIREN, SoundSource.BLOCKS,
                        critical() ? 1.2f : 0.7f, critical() ? 1.25f : 1);
            }
        }
    }

    private static void flash(ServerLevel level, BlockPos around, boolean on) {
        for (BlockPos pos : BlockFinder.find(level, around.offset(-12, -2, -12), around.offset(12, 6, 12),
                state -> state.is(LabBlocks.WARNING_LAMP) && state.getValue(AlarmLampBlock.ALARM) != on)) {
            level.setBlock(pos, level.getBlockState(pos).setValue(AlarmLampBlock.ALARM, on), 2);
        }
    }

    private void quiet(ServerLevel level) {
        clock.removeAllPlayers();
        ALARMS.remove(this);
        for (ServerPlayer player : nearby(level)) flash(level, player.blockPosition(), false);
    }

    /** Halls with a rack still standing. A hall is a grid cell of the plan, counted from the entrance. */
    public int hallsLeft() {
        BlockPos entrance = worldPosition.offset(0, -1, -(LabLayout.PITCH + 6));
        return (int) racks.stream().map(at -> BlockPos.asLong(
                Math.floorDiv(at.getX() - entrance.getX() + LabLayout.PITCH / 2, LabLayout.PITCH), 0,
                Math.floorDiv(at.getZ() - entrance.getZ() + LabLayout.PITCH / 2, LabLayout.PITCH)))
                .distinct().count();
    }

    void tick() {
        if (!running) return;
        var level = (ServerLevel) this.level;
        age++;
        alarm(level);
        if (age % 10 == 0) {
            int before = racks.size();
            racks.removeIf(at -> {
                boolean gone = level.hasChunkAt(at) && !level.getBlockState(at).is(LabBlocks.SERVER);
                if (gone) lastLost = at;
                return gone;
            });
            if (racks.size() != before) setChanged();
            if (racks.isEmpty()) {
                finish(level);
                return;
            }
            // Halls that were not loaded when the experiment began light up as they come into range.
            racks.forEach(at -> power(level, at));
            for (ServerPlayer player : nearby(level)) report(player);
        }
        // The first hole forms shortly after the start, then one every few seconds up to the limit.
        if (age % 90 == 30 && !nearby(level).isEmpty() && BlackHoleMod.holesNear(level, worldPosition, REACH) < (critical() ? LAB_HOLES * 2 : LAB_HOLES)) {
            spawnHole(level);
        }
    }

    /** What is where: given by the generator, or found around a terminal somebody placed. */
    void link(List<BlockPos> servers, List<BlockPos> plates, BlockPos entrance) {
        racks.clear();
        racks.addAll(servers);
        emitters.clear();
        emitters.addAll(plates);
        hatch = entrance;
        setChanged();
    }

    private void scan(ServerLevel level) {
        emitters.clear();
        for (BlockPos at : BlockFinder.find(level, worldPosition.offset(-SCAN, -14, -SCAN),
                worldPosition.offset(SCAN, 8, SCAN), state -> state.is(LabBlocks.SERVER) || state.is(LabBlocks.EMITTER))) {
            (level.getBlockState(at).is(LabBlocks.SERVER) ? racks : emitters).add(at);
        }
    }

    private static void power(ServerLevel level, BlockPos at) {
        if (!level.hasChunkAt(at)) return;
        var state = level.getBlockState(at);
        if (state.is(LabBlocks.SERVER) && !state.getValue(ServerRackBlock.LIT)) {
            level.setBlock(at, state.setValue(ServerRackBlock.LIT, true), 3);
        }
    }

    /** Racks and halls left, and where the nearest of them is. */
    private void report(ServerPlayer player) {
        BlockPos nearest = racks.getFirst();
        for (BlockPos at : racks) {
            if (at.distSqr(player.blockPosition()) < nearest.distSqr(player.blockPosition())) nearest = at;
        }
        int height = nearest.getY() - player.getBlockY();
        String level = height < -4 ? "below" : height > 4 ? "above" : "level";
        player.sendOverlayMessage(Component.translatable("blackhole.servers", racks.size(), total, hallsLeft(),
                (int) Math.sqrt(nearest.distSqr(player.blockPosition())), Component.translatable("blackhole.servers." + level)));
    }

    /** A small hole over one of the plates near somebody, never on top of them. The hall's plate goes first. */
    private void spawnHole(ServerLevel level) {
        var random = level.getRandom();
        var players = nearby(level);
        var ready = new ArrayList<BlockPos>();
        for (BlockPos plate : emitters) {
            if (!level.hasChunkAt(plate) || !level.getBlockState(plate).is(LabBlocks.EMITTER)) continue;
            Vec3 centre = Vec3.atCenterOf(plate).add(0, 2, 0);
            if (BlackHoleMod.holesNear(level, plate, 7) > 0) continue;
            double closest = players.stream().mapToDouble(p -> p.position().distanceTo(centre)).min().orElse(1000);
            if (closest > 4 && closest < 40) ready.add(plate);
        }
        if (ready.isEmpty()) return;
        BlockPos plate = age < 90 && ready.contains(emitters.getFirst()) ? emitters.getFirst() : ready.get(random.nextInt(ready.size()));
        BlackHoleMod.spawn(level, Vec3.atCenterOf(plate).add(0, 2, 0), 0.4f + random.nextFloat() * 0.08f,
                age < 90 ? 600 : 360 + random.nextInt(200), false);
        // Sometimes something comes through with it.
        if (age >= 90 && random.nextInt(4) == 0) answer(level, plate);
    }

    private void answer(ServerLevel level, BlockPos plate) {
        if (level.getEntitiesOfClass(Echo.class, new AABB(plate).inflate(32, 8, 32)).size() >= 2) return;
        var random = level.getRandom();
        for (int attempt = 0; attempt < 8; attempt++) {
            BlockPos at = plate.offset(random.nextInt(9) - 4, 1, random.nextInt(9) - 4);
            if (level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty()) continue;
            if (!level.noCollision(LabMobs.ECHO.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at)))) continue;
            LabMobs.spawn(level, LabMobs.ECHO, at);
            return;
        }
    }

    private void finish(ServerLevel level) {
        running = false;
        finished = true;
        keepLoaded(level, false);
        quiet(level);
        level.setBlock(worldPosition, getBlockState().setValue(TerminalBlock.LIT, false), 3);
        BlackHoleMod.removeNear(level, worldPosition, REACH + 16);
        // The hatch is straight behind the terminal; the sky above it is where the rest happens.
        Finale.start(level, hatch != null ? hatch : worldPosition.offset(0, 0, -26),
                lastLost != null ? lastLost : worldPosition);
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
        var box = new AABB(worldPosition).inflate(REACH, 30, REACH);
        return level.players().stream().filter(p -> !p.isSpectator() && box.contains(p.position())).toList();
    }

    private void keepLoaded(ServerLevel level, boolean on) {
        level.setChunkForced(SectionPos.blockToSectionCoord(worldPosition.getX()),
                SectionPos.blockToSectionCoord(worldPosition.getZ()), on);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (running && level instanceof ServerLevel server) {
            keepLoaded(server, false);
            quiet(server);
        }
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
        output.putInt("left", left);
        output.putIntArray("racks", pack(racks));
        output.putIntArray("emitters", pack(emitters));
        if (hatch != null) output.putIntArray("hatch", pack(List.of(hatch)));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        running = input.getBooleanOr("running", false);
        finished = input.getBooleanOr("finished", false);
        total = input.getIntOr("total", 0);
        left = input.getIntOr("left", COUNTDOWN);
        unpack(input, "racks", racks);
        unpack(input, "emitters", emitters);
        var entrance = new ArrayList<BlockPos>();
        unpack(input, "hatch", entrance);
        hatch = entrance.isEmpty() ? null : entrance.getFirst();
    }

    private static int[] pack(List<BlockPos> places) {
        return places.stream().flatMapToInt(p -> java.util.stream.IntStream.of(p.getX(), p.getY(), p.getZ())).toArray();
    }

    private static void unpack(ValueInput input, String name, List<BlockPos> into) {
        into.clear();
        int[] saved = input.getIntArray(name).orElse(new int[0]);
        for (int i = 0; i + 2 < saved.length; i += 3) into.add(new BlockPos(saved[i], saved[i + 1], saved[i + 2]));
    }
}
