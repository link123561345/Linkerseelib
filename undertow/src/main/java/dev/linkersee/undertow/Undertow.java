package dev.linkersee.undertow;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Envelope;
import dev.linkersee.lib.Linkerseelib;
import dev.linkersee.lib.Mixer;
import dev.linkersee.lib.Signals;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class Undertow implements ClientModInitializer {
    private final Envelope hunger = new Envelope(3, 0, 2);
    private final Envelope air = new Envelope(0.8f, 0, 1.5f);
    private final Envelope fear = new Envelope(0.15f, 0.4f, 1.2f);
    private Tuning tuning;
    private final Envelope hurt = new Envelope(0.4f, 0, 2);
    private final Envelope concussion = new Envelope(0.05f, 1.5f, 1.8f);
    private final Envelope beat = new Envelope(0, 0.05f, 0.15f);
    private final Envelope tape = new Envelope(1.5f, 0, 1);
    private float blastCooldown;

    @Override
    public void onInitializeClient() {
        tuning = Tuning.load(FabricLoader.getInstance().getConfigDir().resolve("undertow.json"));
        Linkerseelib.register(this::hunger);
        Linkerseelib.register(this::drowning);
        Linkerseelib.register(this::fear);
        Linkerseelib.register(this::injury);
        Linkerseelib.register(this::blast);
        Linkerseelib.register(this::music);
        HeadHits.register(tuning);
        Music.register();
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
        mixer.request(Channel.MUFFLE, level * tuning.drowningMuffle);
        if (signals.airLoss() > 0.45f) Sounds.sustain("choke", level * tuning.chokeVolume);
    }

    private void injury(Signals signals, Mixer mixer, float dt) {
        float level = hurt.update(ramp(signals.injury(), tuning.injuryStart, tuning.injuryFull), dt);
        mixer.request(Channel.REDNESS, level);
        if (level > 0) Sounds.sustain("faint", level * tuning.lowHealthVolume);
    }

    private void blast(Signals signals, Mixer mixer, float dt) {
        float proximity = signals.blast();
        if (proximity > 0 && blastCooldown <= 0) {
            String range = proximity > 0.75f ? "near" : proximity > 0.45f ? "mid" : "far";
            Sounds.play("blast_" + range + (enclosed() ? "_echo" : ""), tuning.blastVolume * (0.4f + 0.6f * proximity));
            // A chain of TNT must not stack into one loud tone.
            blastCooldown = 0.6f;
        }
        blastCooldown -= dt;
        // Only a blast within about 20 blocks stuns.
        float stun = concussion.update(ramp(proximity, 0.55f, 0.85f), dt);
        mixer.request(Channel.NOISE, stun);
        mixer.request(Channel.DESATURATION, stun * 0.7f);
        mixer.request(Channel.MUFFLE, stun * 0.6f);
    }

    /** A roof and walls within reach: caves, mines, halls. */
    private static boolean enclosed() {
        var client = Minecraft.getInstance();
        var eyes = BlockPos.containing(client.player.getEyePosition());
        int hits = 0;
        boolean roof = false;
        for (Direction direction : Direction.values()) {
            for (int i = 1; i <= 16; i++) {
                if (client.level.getBlockState(eyes.relative(direction, i)).isAir()) continue;
                if (direction == Direction.UP) roof = true;
                if (direction != Direction.DOWN) hits++;
                break;
            }
        }
        return roof && hits >= 4;
    }

    private void music(Signals signals, Mixer mixer, float dt) {
        float nearness = Music.nearness();
        boolean scary = Music.scary();
        float kick = beat.update(scary ? 0 : Music.beat() * nearness, dt);
        mixer.request(Channel.PULSE, kick * tuning.beatStrength);
        float worn = tape.update(scary ? nearness * tuning.tapeStrength : 0, dt);
        mixer.request(Channel.VHS, worn);
        if (worn > 0) Sounds.sustain("hiss", worn * 0.25f);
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
