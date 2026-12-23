package dev.linkersee.undertow;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

final class Sounds {
    private static final Map<String, Loop> LOOPS = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private Sounds() {
    }

    /** Slight pitch variation keeps repeats from sounding identical. */
    static void play(String name, float volume) {
        float pitch = 0.92f + RANDOM.nextFloat() * 0.16f;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event(name), pitch, volume));
    }

    /** Call every tick while the loop should be heard. */
    static void sustain(String name, float volume) {
        var manager = Minecraft.getInstance().getSoundManager();
        Loop loop = LOOPS.get(name);
        if (loop == null || loop.isStopped()) {
            loop = new Loop(name);
            LOOPS.put(name, loop);
            manager.play(loop);
        }
        loop.keep(volume);
    }

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("undertow", name));
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private int idleTicks;

        Loop(String name) {
            super(event(name), SoundSource.PLAYERS, RandomSource.create());
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.01f;
        }

        void keep(float level) {
            volume = Math.max(0.01f, level);
            idleTicks = 0;
        }

        @Override
        public void tick() {
            // Effects are not ticked in creative or after leaving the world.
            if (++idleTicks > 3) stop();
        }
    }
}
