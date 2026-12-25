package dev.linkersee.blackhole;

import dev.linkersee.lib.Cinematic;
import dev.linkersee.lib.Spline;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The camera of the ending. It rises from the player's eyes to the ceiling, cuts through the ground to a low
 * wide view of the land, cranes up and around as the hole takes the soil, leans in before the collapse, is
 * shaken by it, pulls away and returns.
 */
final class FinaleShot {
    private static final float CUT = 34;
    private static final float LEAVE = 270;
    private static final float BURST = 232;

    // Keyframes of the part above ground: time, where the camera stands and what it looks at (both from the
    // hatch), and the lens.
    private static final float[] TIMES = {CUT, 80, 140, 200, 226, 240, LEAVE + 15};
    private static final Vec3[] PLACES = {new Vec3(-14, 5, -26), new Vec3(-7, 17, -34), new Vec3(2, 26, -38),
            new Vec3(12, 29, -34), new Vec3(11, 30, -31), new Vec3(8, 31, -39), new Vec3(5, 33, -46)};
    private static final Vec3[] TARGETS = {new Vec3(0, 10, 0), new Vec3(0, 27, 0), new Vec3(0, 35, 0),
            new Vec3(0, 40, 0), new Vec3(0, 41, 0), new Vec3(0, 32, 0), new Vec3(0, 20, 0)};
    private static final Vec3[] LENS = {lens(62), lens(60), lens(68), lens(58), lens(50), lens(76), lens(68)};

    private FinaleShot() {
    }

    private static Vec3 lens(double fov) {
        return new Vec3(fov, 0, 0);
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(FinaleSync.TYPE, (sync, context) -> play(sync));
    }

    private static void play(FinaleSync sync) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null) return;
        Vec3 eye = player.getEyePosition();
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        float fov = minecraft.options.fov().get();
        var ground = new Vec3(sync.x(), sync.y(), sync.z());
        Cinematic.play(Finale.LENGTH, t -> frame(t, eye, yaw, pitch, fov, ground));
    }

    private static Cinematic.Frame frame(float t, Vec3 eye, float yaw, float pitch, float fov, Vec3 ground) {
        if (t < CUT) {
            float up = HoleView.smooth(t / CUT);
            return new Cinematic.Frame(eye.add(0, up * 1.6, 0), yaw + Mth.wrapDegrees(-yaw) * up,
                    Mth.lerp(up, pitch, -65), Mth.lerp(up, fov, 55), HoleView.smooth((t - 20) / 14), 0);
        }
        if (t >= LEAVE + 15) {
            return new Cinematic.Frame(eye, yaw, pitch, fov, 1 - HoleView.smooth((t - LEAVE - 15) / 15), 0);
        }
        Vec3 at = ground.add(Spline.at(TIMES, PLACES, t));
        Vec3 aim = ground.add(Spline.at(TIMES, TARGETS, t)).subtract(at);
        float down = (float) -Math.toDegrees(Math.atan2(aim.y, Math.sqrt(aim.x * aim.x + aim.z * aim.z)));
        float turn = (float) -Math.toDegrees(Math.atan2(aim.x, aim.z));
        float black = Math.max(1 - HoleView.smooth((t - CUT - 2) / 16), HoleView.smooth((t - LEAVE) / 14));
        // A rumble while the land is torn up, and a blow when the hole collapses.
        float shake = 0.18f * HoleView.smooth((t - 80) / 40) * (1 - HoleView.smooth((t - 200) / 30))
                + HoleView.smooth((t - BURST) / 4) * (1 - HoleView.smooth((t - BURST - 6) / 26));
        return new Cinematic.Frame(at, turn, down, (float) Spline.at(TIMES, LENS, t).x, black, Math.min(1, shake));
    }
}
