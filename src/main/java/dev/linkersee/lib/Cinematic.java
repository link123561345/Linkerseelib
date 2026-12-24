package dev.linkersee.lib;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * A scripted camera. While a shot plays, the camera leaves the player, the interface gives way to letterbox bars
 * and held keys are released. Only the picture moves: the player stays where the server has them.
 */
public final class Cinematic {
    /** One moment of a shot. {@code black} is how far the picture is faded out, 0..1. */
    public record Frame(Vec3 position, float yaw, float pitch, float black) {
    }

    /** The script of a shot: the frame for any time in ticks, fractions included. */
    public interface Shot {
        Frame at(float ticks);
    }

    private static final int BARS_TICKS = 12;

    private static Shot shot;
    private static ClientLevel level;
    private static int length;
    private static int age;
    private static CameraType before;

    private Cinematic() {
    }

    public static void play(int ticks, Shot script) {
        var minecraft = Minecraft.getInstance();
        // Third person for the length of the shot: it is what keeps the hand and its item off the screen.
        if (shot == null) before = minecraft.options.getCameraType();
        minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        shot = script;
        level = minecraft.level;
        length = ticks;
        age = 0;
    }

    public static void stop() {
        if (shot != null) Minecraft.getInstance().options.setCameraType(before);
        shot = null;
    }

    public static boolean playing() {
        return shot != null;
    }

    /** The frame to show now, or null when nothing plays. */
    public static Frame frame(float partial) {
        return shot == null ? null : shot.at(Math.min(length, age + partial));
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(Cinematic::tick);
        // Every vanilla element steps aside while a shot plays. The list is read off the class so that none is missed.
        for (Field field : VanillaHudElements.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != Identifier.class) continue;
            try {
                HudElementRegistry.replaceElement((Identifier) field.get(null), vanilla -> (graphics, delta) -> {
                    if (shot == null) vanilla.extractRenderState(graphics, delta);
                });
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("linkerseelib", "cinematic"),
                (graphics, delta) -> overlay(graphics, delta.getGameTimeDeltaPartialTick(false)));
    }

    private static void tick(Minecraft minecraft) {
        if (shot == null) return;
        if (minecraft.player == null || minecraft.level != level || !minecraft.player.isAlive()) {
            stop();
            return;
        }
        if (minecraft.isPaused()) return;
        KeyMapping.releaseAll();
        if (++age >= length) stop();
    }

    private static void overlay(GuiGraphicsExtractor graphics, float partial) {
        Frame frame = frame(partial);
        if (frame == null) return;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float ease = Math.clamp(Math.min(age + partial, length - age - partial) / BARS_TICKS, 0, 1);
        int bar = Math.round(height * 0.1f * ease);
        graphics.fill(0, 0, width, bar, 0xFF000000);
        graphics.fill(0, height - bar, width, height, 0xFF000000);
        int alpha = Math.round(Math.clamp(frame.black(), 0, 1) * 255);
        if (alpha > 0) graphics.fill(0, 0, width, height, alpha << 24);
    }
}
