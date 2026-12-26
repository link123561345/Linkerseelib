package dev.linkersee.lib;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** {@code /cine}: make your own shot in the game by flying to places and marking them. */
final class CinematicCommands {
    /** A marked point. {@code seconds} is the time taken to get here from the one before. */
    private record Point(double x, double y, double z, float yaw, float pitch, float fov, float seconds) {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int FADE = 14;
    private static final List<Point> POINTS = new ArrayList<>();
    private static float fov = 60;

    private CinematicCommands() {
    }

    static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            dispatcher.register(tree("linkerseecine"));
            // The short name only if nobody else has taken it.
            if (dispatcher.getRoot().getChild("cine") == null) dispatcher.register(tree("cine"));
        });
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> tree(String name) {
        return ClientCommands.literal(name)
                        .executes(c -> say(c.getSource(), "help"))
                        .then(ClientCommands.literal("point")
                                .executes(c -> point(c.getSource(), 3))
                                .then(ClientCommands.argument("seconds", FloatArgumentType.floatArg(0.2f, 60))
                                        .executes(c -> point(c.getSource(), FloatArgumentType.getFloat(c, "seconds")))))
                        .then(ClientCommands.literal("fov")
                                .then(ClientCommands.argument("degrees", FloatArgumentType.floatArg(20, 110)).executes(c -> {
                                    fov = FloatArgumentType.getFloat(c, "degrees");
                                    return say(c.getSource(), "fov", fov);
                                })))
                        .then(ClientCommands.literal("undo").executes(c -> {
                            if (!POINTS.isEmpty()) POINTS.removeLast();
                            return say(c.getSource(), "count", POINTS.size());
                        }))
                        .then(ClientCommands.literal("clear").executes(c -> {
                            POINTS.clear();
                            return say(c.getSource(), "count", 0);
                        }))
                        .then(ClientCommands.literal("list").executes(c -> {
                            for (int i = 0; i < POINTS.size(); i++) {
                                Point p = POINTS.get(i);
                                say(c.getSource(), "entry", i + 1, Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z),
                                        p.seconds, p.fov);
                            }
                            return say(c.getSource(), "count", POINTS.size());
                        }))
                        .then(ClientCommands.literal("play").executes(c -> play(c.getSource())))
                        .then(ClientCommands.literal("stop").executes(c -> {
                            Cinematic.stop();
                            return 1;
                        }))
                        .then(ClientCommands.literal("save")
                                .then(ClientCommands.argument("name", StringArgumentType.word())
                                        .executes(c -> save(c.getSource(), StringArgumentType.getString(c, "name")))))
                        .then(ClientCommands.literal("load")
                                .then(ClientCommands.argument("name", StringArgumentType.word())
                                        .executes(c -> load(c.getSource(), StringArgumentType.getString(c, "name")))));
    }

    private static int point(FabricClientCommandSource source, float seconds) {
        var player = Minecraft.getInstance().player;
        Vec3 eye = player.getEyePosition();
        POINTS.add(new Point(eye.x, eye.y, eye.z, player.getYRot(), player.getXRot(), fov, seconds));
        return say(source, "added", POINTS.size());
    }

    private static int play(FabricClientCommandSource source) {
        if (POINTS.size() < 2) return say(source, "few");
        float[] times = new float[POINTS.size()];
        Vec3[] places = new Vec3[times.length];
        Vec3[] looks = new Vec3[times.length];
        float yaw = POINTS.getFirst().yaw;
        for (int i = 0; i < times.length; i++) {
            Point p = POINTS.get(i);
            // Unwrapped, so a turn goes the short way instead of spinning through north.
            yaw += Mth.wrapDegrees(p.yaw - yaw);
            times[i] = i == 0 ? 0 : times[i - 1] + p.seconds * 20;
            places[i] = new Vec3(p.x, p.y, p.z);
            looks[i] = new Vec3(yaw, p.pitch, p.fov);
        }
        int length = Mth.ceil(times[times.length - 1]) + FADE;
        Cinematic.playSkippable(length, t -> {
            Vec3 look = Spline.at(times, looks, t);
            float black = Math.max(1 - t / FADE, 1 - (length - t) / FADE);
            return new Cinematic.Frame(Spline.at(times, places, t), (float) look.x, (float) look.y, (float) look.z,
                    Math.clamp(black, 0, 1), 0);
        });
        return 1;
    }

    private static Path file(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve("linkerseelib").resolve("cinematics").resolve(name + ".json");
    }

    private static int save(FabricClientCommandSource source, String name) {
        // A word argument may hold dots; a path must not climb out of the folder.
        if (name.contains("..")) return say(source, "error", name);
        try {
            Path path = file(name);
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(POINTS));
            return say(source, "saved", name);
        } catch (IOException e) {
            return say(source, "error", e.getMessage());
        }
    }

    private static int load(FabricClientCommandSource source, String name) {
        if (name.contains("..")) return say(source, "error", name);
        try {
            Point[] loaded = GSON.fromJson(Files.readString(file(name)), Point[].class);
            POINTS.clear();
            POINTS.addAll(List.of(loaded));
            return say(source, "count", POINTS.size());
        } catch (IOException | RuntimeException e) {
            return say(source, "error", name);
        }
    }

    private static int say(FabricClientCommandSource source, String key, Object... values) {
        source.sendFeedback(Component.translatable("linkerseelib.cine." + key, values));
        return 1;
    }
}
