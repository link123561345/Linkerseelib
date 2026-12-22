package dev.linkersee.undertow;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Envelope;
import dev.linkersee.lib.Linkerseelib;
import dev.linkersee.lib.Mixer;
import dev.linkersee.lib.Signals;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class Undertow implements ClientModInitializer {
    private final Envelope hunger = new Envelope(3, 0, 2);
    private final Envelope air = new Envelope(0.8f, 0, 1.5f);
    private final Envelope fear = new Envelope(0.15f, 0.4f, 1.2f);
    private Tuning tuning;
    private final Envelope hurt = new Envelope(0.4f, 0, 2);
    private float blastCooldown;

    @Override
    public void onInitializeClient() {
        tuning = Tuning.load(FabricLoader.getInstance().getConfigDir().resolve("undertow.json"));
        Linkerseelib.register(this::hunger);
        Linkerseelib.register(this::drowning);
        Linkerseelib.register(this::fear);
        Linkerseelib.register(this::injury);
        Linkerseelib.register(this::blast);
    }

    private void hunger(Signals signals, Mixer mixer, float dt) {
        float level = hunger.update(ramp(signals.hunger(), tuning.hungerStart, tuning.hungerFull), dt);
        mixer.request(Channel.DESATURATION, level);
        float tremor = ramp(signals.hunger(), tuning.tremorStart, 1);
        // Scaled by the envelope so the tremor fades in together with the color.
        mixer.request(Channel.SHAKE, tremor * level);
    }

    private void drowning(Signals signals, Mixer mixer, float dt) {
        float level = air.update(ramp(signals.airLoss(), tuning.airStart, 1), dt);
        mixer.request(Channel.FOCUS, level);
        mixer.request(Channel.FOV_NARROWING, level * tuning.airNarrowing);
    }

    private void injury(Signals signals, Mixer mixer, float dt) {
        float level = hurt.update(ramp(signals.injury(), tuning.injuryStart, tuning.injuryFull), dt);
        mixer.request(Channel.REDNESS, level);
        if (level > 0) Ringing.sustain(level * tuning.lowHealthVolume);
    }

    private void blast(Signals signals, Mixer mixer, float dt) {
        if (signals.blast() > 0 && blastCooldown <= 0) {
            Ringing.blast(tuning.blastVolume * (0.4f + 0.6f * signals.blast()));
            // A chain of TNT must not stack into one loud tone.
            blastCooldown = 2;
        }
        blastCooldown -= dt;
    }

    private void fear(Signals signals, Mixer mixer, float dt) {
        // A cave sound only counts for its first two seconds or so.
        float cave = signals.caveSound() > 0.65f ? tuning.caveFlicker : 0;
        float target = Math.max(signals.warden() * tuning.wardenFlicker, cave);
        mixer.request(Channel.LIGHT_FLICKER, fear.update(target, dt));
    }

    private static float ramp(float value, float from, float to) {
        return Math.clamp((value - from) / Math.max(to - from, 0.001f), 0, 1);
    }
}
