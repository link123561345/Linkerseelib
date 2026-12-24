package dev.linkersee.blackhole;

import dev.linkersee.lib.Cinematic;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The camera of the ending. Seven seconds of climbing: up from the player's eyes to the ceiling, a cut through
 * the ground, and on up until the sky fills the frame. Then it watches, and returns.
 */
final class FinaleShot {
    private static final float CUT = 34;
    private static final float TOP = 140;
    private static final float LEAVE = 270;

    private FinaleShot() {
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(FinaleSync.TYPE, (sync, context) -> play(sync));
    }

    private static void play(FinaleSync sync) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Vec3 eye = player.getEyePosition();
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        var ground = new Vec3(sync.x(), sync.y(), sync.z());
        Cinematic.play(Finale.LENGTH, t -> frame(t, eye, yaw, pitch, ground));
    }

    private static Cinematic.Frame frame(float t, Vec3 eye, float yaw, float pitch, Vec3 ground) {
        if (t < CUT) {
            float up = HoleView.smooth(t / CUT);
            return new Cinematic.Frame(eye.add(0, up * 1.6, 0), yaw + Mth.wrapDegrees(-yaw) * up,
                    Mth.lerp(up, pitch, -65), HoleView.smooth((t - 20) / 14));
        }
        if (t >= LEAVE + 15) {
            return new Cinematic.Frame(eye, yaw, pitch, 1 - HoleView.smooth((t - LEAVE - 15) / 15));
        }
        float climb = HoleView.smooth((t - CUT) / (TOP - CUT));
        float drift = HoleView.smooth((t - TOP) / (LEAVE - TOP));
        Vec3 at = ground.add(Mth.sin(drift * 1.2f) * 9, 4 + 22 * climb + 3 * drift, -22 - 14 * climb - 4 * drift);
        // The gaze starts on the land and lifts to the hole, stopping short so the torn ground stays in view.
        Vec3 aim = ground.add(0, Finale.HOLE_HEIGHT - 11, 0).subtract(at);
        float toSky = (float) -Math.toDegrees(Math.atan2(aim.y, Math.sqrt(aim.x * aim.x + aim.z * aim.z)));
        float lift = HoleView.smooth((t - 55) / (TOP - 55));
        float turn = (float) -Math.toDegrees(Math.atan2(ground.x - at.x, ground.z - at.z));
        float black = Math.max(1 - HoleView.smooth((t - CUT - 2) / 16), HoleView.smooth((t - LEAVE) / 14));
        return new Cinematic.Frame(at, turn, Mth.lerp(lift, 24, toSky), black);
    }
}
