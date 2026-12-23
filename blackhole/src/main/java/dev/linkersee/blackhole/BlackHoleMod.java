package dev.linkersee.blackhole;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

public final class BlackHoleMod implements ModInitializer {
    private static final int MAX_ACTIVE = 4;
    private final List<Active> active = new ArrayList<>();

    private record Active(ServerLevel level, BlackHole hole) {
    }

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                Commands.literal("blackhole")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("spawn")
                                .executes(c -> spawn(c, 2, 20, false))
                                .then(Commands.argument("radius", FloatArgumentType.floatArg(0.5f, 6))
                                        .executes(c -> spawn(c, radius(c), 20, false))
                                        .then(Commands.argument("seconds", IntegerArgumentType.integer(4, 120))
                                                .executes(c -> spawn(c, radius(c), seconds(c), false))
                                                .then(Commands.argument("blocks", BoolArgumentType.bool())
                                                        .executes(c -> spawn(c, radius(c), seconds(c),
                                                                BoolArgumentType.getBool(c, "blocks")))))))
                        .then(Commands.literal("clear").executes(c -> {
                            clear();
                            return 1;
                        }))));
        ServerTickEvents.END_LEVEL_TICK.register(level ->
                active.removeIf(a -> a.level == level && !a.hole.tick()));
        // The display entities would otherwise be saved with the world.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
    }

    private static float radius(CommandContext<CommandSourceStack> context) {
        return FloatArgumentType.getFloat(context, "radius");
    }

    private static int seconds(CommandContext<CommandSourceStack> context) {
        return IntegerArgumentType.getInteger(context, "seconds");
    }

    private int spawn(CommandContext<CommandSourceStack> context, float radius, int seconds, boolean blocks) {
        var source = context.getSource();
        if (active.size() >= MAX_ACTIVE) {
            source.sendFailure(Component.literal("Too many black holes"));
            return 0;
        }
        // Spawned at the command position, lifted so the disk clears the ground.
        var centre = source.getPosition().add(0, radius * 2, 0);
        active.add(new Active(source.getLevel(), new BlackHole(source.getLevel(), centre, radius, seconds * 20, blocks)));
        return 1;
    }

    private void clear() {
        active.forEach(a -> a.hole.remove());
        active.clear();
    }
}
