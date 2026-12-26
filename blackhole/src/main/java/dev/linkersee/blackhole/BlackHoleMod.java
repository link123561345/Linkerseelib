package dev.linkersee.blackhole;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.linkersee.blackhole.lab.LabBlocks;
import dev.linkersee.blackhole.lab.LabBuilder;
import dev.linkersee.blackhole.lab.LabLayout;
import dev.linkersee.blackhole.lab.LabStructure;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class BlackHoleMod implements ModInitializer {
    private static final int MAX_ACTIVE = 4;
    private static final List<BlackHole> active = new ArrayList<>();
    private static int nextId;

    @Override
    public void onInitialize() {
        LabBlocks.register();
        dev.linkersee.blackhole.flowers.Flowers.register();
        PayloadTypeRegistry.clientboundPlay().register(HoleSync.TYPE, HoleSync.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(FinaleSync.TYPE, FinaleSync.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(Finale::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> Finale.cancel());
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                Commands.literal("blackhole")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("spawn")
                                .executes(c -> spawn(c, 1, 20, false))
                                .then(Commands.argument("radius", FloatArgumentType.floatArg(0.5f, 6))
                                        .executes(c -> spawn(c, radius(c), 20, false))
                                        .then(Commands.argument("seconds", IntegerArgumentType.integer(4, 120))
                                                .executes(c -> spawn(c, radius(c), seconds(c), false))
                                                .then(Commands.argument("blocks", BoolArgumentType.bool())
                                                        .executes(c -> spawn(c, radius(c), seconds(c),
                                                                BoolArgumentType.getBool(c, "blocks")))))))
                        .then(labCommand())
                        .then(Commands.literal("finale").executes(c -> {
                            var at = BlockPos.containing(c.getSource().getPosition());
                            Finale.start(c.getSource().getLevel(), at, at);
                            return 1;
                        }))
                        .then(Commands.literal("clear").executes(c -> {
                            clear();
                            return 1;
                        }))));
        ServerTickEvents.END_LEVEL_TICK.register(level ->
                active.removeIf(hole -> hole.level == level && !hole.tick()));
        // A hole belongs to one session of one world.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> active.clear());
    }

    /** {@code /blackhole lab [floor] [style]}: builds a laboratory, of the kind given or a random one. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> labCommand() {
        var floor = Commands.argument("floor", BlockPosArgument.blockPos())
                .executes(c -> lab(c, BlockPosArgument.getBlockPos(c, "floor"), null));
        for (LabLayout.Style style : LabLayout.Style.values()) {
            floor.then(Commands.literal(style.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(c -> lab(c, BlockPosArgument.getBlockPos(c, "floor"), style)));
        }
        return Commands.literal("lab").executes(c -> {
            var at = BlockPos.containing(c.getSource().getPosition());
            int y = LabStructure.floorFor(at.getY(), c.getSource().getLevel().getMinY());
            return lab(c, new BlockPos(at.getX(), y, at.getZ()), null);
        }).then(floor);
    }

    private static int lab(CommandContext<CommandSourceStack> context, BlockPos floor, LabLayout.Style style) {
        var source = context.getSource();
        var level = source.getLevel();
        int surface = Math.max(floor.getY(), BlockPos.containing(source.getPosition()).getY());
        LabBuilder.build(level, floor, surface, floor.asLong(), style);
        return 1;
    }

    /** Forms a hole, unless as many as can be drawn exist already. */
    public static boolean spawn(ServerLevel level, Vec3 centre, float radius, int ticks, boolean blocks) {
        if (active.size() >= MAX_ACTIVE) return false;
        active.add(new BlackHole(++nextId, level, centre, radius, ticks, blocks));
        return true;
    }

    /** A hole for show: it pulls nothing and does not count against the limit. */
    public static void spawnSky(ServerLevel level, Vec3 centre, float radius, int ticks) {
        var hole = new BlackHole(++nextId, level, centre, radius, ticks, false);
        hole.harmless = true;
        // Those further off are shown one of their own, towards this place.
        hole.seenOnlyWithin(Finale.NEAR);
        active.add(hole);
    }

    public static int holesNear(ServerLevel level, BlockPos pos, int reach) {
        return (int) active.stream().filter(hole -> hole.isNear(level, pos, reach)).count();
    }

    public static void removeNear(ServerLevel level, BlockPos pos, int reach) {
        active.removeIf(hole -> {
            if (!hole.isNear(level, pos, reach)) return false;
            hole.remove();
            return true;
        });
    }

    private static float radius(CommandContext<CommandSourceStack> context) {
        return FloatArgumentType.getFloat(context, "radius");
    }

    private static int seconds(CommandContext<CommandSourceStack> context) {
        return IntegerArgumentType.getInteger(context, "seconds");
    }

    private int spawn(CommandContext<CommandSourceStack> context, float radius, int seconds, boolean blocks) {
        var source = context.getSource();
        // Spawned at the command position, lifted so the disk clears the ground.
        var centre = source.getPosition().add(0, radius * 2.5 + 1, 0);
        if (!spawn(source.getLevel(), centre, radius, seconds * 20, blocks)) {
            source.sendFailure(Component.translatable("blackhole.too_many"));
            return 0;
        }
        return 1;
    }

    private void clear() {
        active.forEach(BlackHole::remove);
        active.clear();
    }
}
