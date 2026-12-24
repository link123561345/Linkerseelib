package dev.linkersee.lib;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * A scripted camera. While a shot plays, the camera leaves the player; the interface, the hands, name tags and
 * pop-ups disappear; the picture gets a wide-screen frame and a film grade. Only the picture moves: the player
 * stays where the server has them.
 */
public final class Cinematic {
    /**
     * One moment of a shot.
     *
     * @param fov   vertical field of view in degrees
     * @param black how far the picture is faded out, 0..1
     * @param shake tremor of the camera, 0..1
     */
    public record Frame(Vec3 position, float yaw, float pitch, float fov, float black, float shake) {
    }

    /** The script of a shot: the frame for any time in ticks, fractions included. */
    public interface Shot {
        Frame at(float ticks);
    }

    private static final int BARS_TICKS = 16;
    private static final float SCOPE = 2.39f;

    private static Shot shot;
    private static ClientLevel level;
    private static int length;
    private static int age;
    private static boolean skippable;
    private static boolean hidHud;
    private static CameraType before;

    private Cinematic() {
    }

    /** A shot that runs to its end. */
    public static void play(int ticks, Shot script) {
        start(ticks, script, false);
    }

    /** A shot the viewer can leave by opening any screen, Escape included. */
    public static void playSkippable(int ticks, Shot script) {
        start(ticks, script, true);
    }

    private static void start(int ticks, Shot script, boolean canSkip) {
        var minecraft = Minecraft.getInstance();
        if (shot == null) {
            before = minecraft.options.getCameraType();
            // The same switch as F1, put back afterwards.
            hidHud = !minecraft.gui.hud.isHidden();
            if (hidHud) minecraft.gui.hud.toggle();
        }
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        shot = script;
        level = minecraft.level;
        length = ticks;
        age = 0;
        skippable = canSkip;
    }

    public static void stop() {
        if (shot == null) return;
        var minecraft = Minecraft.getInstance();
        minecraft.options.setCameraType(before);
        if (hidHud && minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle();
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
    }

    private static void tick(Minecraft minecraft) {
        if (shot == null) return;
        if (minecraft.player == null || minecraft.level != level || !minecraft.player.isAlive()
                || skippable && minecraft.gui.screen() != null) {
            stop();
            return;
        }
        if (minecraft.isPaused()) return;
        KeyMapping.releaseAll();
        if (++age >= length) stop();
    }

    /** The only thing drawn over the world during a shot. */
    public static void overlay(GuiGraphicsExtractor graphics, float partial) {
        Frame frame = frame(partial);
        if (frame == null) return;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float ease = Math.clamp(Math.min(age + partial, length - age - partial) / BARS_TICKS, 0, 1);
        ease = ease * ease * (3 - 2 * ease);
        int bar = Math.round(Math.max(height * 0.1f, (height - width / SCOPE) / 2) * ease);
        graphics.fill(0, 0, width, bar, 0xFF000000);
        graphics.fill(0, height - bar, width, height, 0xFF000000);
        int alpha = Math.round(Math.clamp(frame.black(), 0, 1) * 255);
        if (alpha > 0) graphics.fill(0, 0, width, height, alpha << 24);
    }
}
