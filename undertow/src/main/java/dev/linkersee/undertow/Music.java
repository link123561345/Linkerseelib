package dev.linkersee.undertow;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Follows the disc playing in a jukebox and finds its beats from the audio file itself. */
final class Music {
    private static final Set<String> SCARY = Set.of("music_disc.11", "music_disc.13", "music_disc.5");

    private static SoundInstance disc;
    private static CompletableFuture<float[]> beats;
    private static int position;
    private static boolean listening;

    private Music() {
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!listening) {
                client.getSoundManager().addListener((sound, events, range) -> heard(sound));
                listening = true;
            }
            if (disc == null || client.isPaused()) return;
            position++;
            // A short grace period: a new sound is not reported as active right away.
            if (position > 20 && !client.getSoundManager().isActive(disc)) disc = null;
        });
    }

    private static void heard(SoundInstance sound) {
        if (!sound.getIdentifier().getPath().startsWith("music_disc.")) return;
        disc = sound;
        position = 0;
        Identifier file = sound.getSound().getPath();
        var resources = Minecraft.getInstance().getResourceManager();
        beats = CompletableFuture.supplyAsync(() -> {
            try (InputStream in = resources.open(file)) {
                return analyse(new JOrbisAudioStream(in));
            } catch (IOException e) {
                LoggerFactory.getLogger("undertow").warn("Cannot read {}", file, e);
                return new float[0];
            }
        });
    }

    /** 1 next to the jukebox, fading to 0 with distance; 0 when nothing plays. */
    static float nearness() {
        var player = Minecraft.getInstance().player;
        if (disc == null || player == null) return 0;
        double distance = Math.sqrt(player.distanceToSqr(disc.getX(), disc.getY(), disc.getZ()));
        return (float) Math.clamp((48 - distance) / 32, 0, 1);
    }

    static boolean scary() {
        return disc != null && SCARY.contains(disc.getIdentifier().getPath());
    }

    /** Strength of a beat falling on this tick. */
    static float beat() {
        float[] found = beats == null ? null : beats.getNow(null);
        return disc == null || found == null || position >= found.length ? 0 : found[position];
    }

    /** One value per 50 ms: how far loudness jumps above the last second's average. */
    private static float[] analyse(JOrbisAudioStream stream) throws IOException {
        var format = stream.getFormat();
        int window = (int) (format.getSampleRate() / 20) * format.getChannels();
        float[][] loudness = {new float[4096]};
        int[] windows = {0};
        int[] filled = {0};
        double[] sum = {0};
        boolean more = true;
        while (more) {
            more = stream.readChunk(sample -> {
                sum[0] += sample * sample;
                if (++filled[0] < window) return;
                if (windows[0] == loudness[0].length) loudness[0] = Arrays.copyOf(loudness[0], windows[0] * 2);
                loudness[0][windows[0]++] = (float) Math.sqrt(sum[0] / window);
                filled[0] = 0;
                sum[0] = 0;
            });
        }
        float[] result = new float[windows[0]];
        float recent = 0;
        int last = -10;
        for (int i = 0; i < result.length; i++) {
            float value = loudness[0][i];
            float average = recent / Math.clamp(i, 1, 20);
            if (i > 0 && value > average * 1.25f && value > 0.02f && i - last >= 5) {
                result[i] = Math.min(1, (value / Math.max(average, 0.001f) - 1) * 1.5f);
                last = i;
            }
            recent += value;
            if (i >= 20) recent -= loudness[0][i - 20];
        }
        return result;
    }
}
