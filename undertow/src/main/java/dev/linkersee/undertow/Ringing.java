package dev.linkersee.undertow;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** The low-health noise: a loop that stops by itself once nothing keeps it alive. */
final class Ringing extends AbstractTickableSoundInstance {
    private static final SoundEvent BLAST = event("blast");
    private int idleTicks;

    private Ringing() {
        super(event("faint"), SoundSource.PLAYERS, RandomSource.create());
        looping = true;
        relative = true;
        attenuation = Attenuation.NONE;
        volume = 0.01f;
    }

    private static Ringing current;

    static void sustain(float level) {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (current == null || current.isStopped()) {
            current = new Ringing();
            sounds.play(current);
        }
        current.volume = Math.max(0.01f, level);
        current.idleTicks = 0;
    }

    static void blast(float level) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(BLAST, 1, level));
    }

    @Override
    public void tick() {
        // Effects are not ticked in creative or after leaving the world.
        if (++idleTicks > 3) stop();
    }

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("undertow", name));
    }
}
