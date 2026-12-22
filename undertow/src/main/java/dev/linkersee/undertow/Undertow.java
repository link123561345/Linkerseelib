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
    private float lastAirLoss;
    private float breathPhase;

    @Override
    public void onInitializeClient() {
        tuning = Tuning.load(FabricLoader.getInstance().getConfigDir().resolve("undertow.json"));
        Linkerseelib.register(this::hunger);
        Linkerseelib.register(this::drowning);
        Linkerseelib.register(this::fear);
    }

    private void hunger(Signals signals, Mixer mixer, float dt) {
        float level = hunger.update(ramp(signals.hunger(), tuning.hungerStart, tuning.hungerFull), dt);
        mixer.request(Channel.DESATURATION, level);
        float tremor = ramp(signals.hunger(), tuning.tremorStart, 1);
        // Scaled by the envelope so the tremor fades in together with the color.
        mixer.request(Channel.SHAKE, tremor * level);
    }

    private void drowning(Signals signals, Mixer mixer, float dt) {
        boolean recovering = signals.airLoss() < lastAirLoss || signals.airLoss() == 0;
        lastAirLoss = signals.airLoss();
        float level = air.update(ramp(signals.airLoss(), tuning.airStart, 1), dt);
        if (level == 0) {
            breathPhase = 0;
            return;
        }
        if (recovering) {
            // Two or three uneven breaths while vision comes back.
            breathPhase += dt * (4 + 2 * level);
            level *= 0.7f + 0.3f * (float) Math.cos(breathPhase);
        }
        mixer.request(Channel.FOCUS, level);
        mixer.request(Channel.FOV_NARROWING, level * tuning.airNarrowing);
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
