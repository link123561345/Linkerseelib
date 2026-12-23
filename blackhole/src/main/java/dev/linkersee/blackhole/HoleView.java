package dev.linkersee.blackhole;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The client's picture of one hole, and the script of its life: a point of light ignites, a horizon opens and
 * the disk spins up, it lives, it falls in on itself, and it bursts.
 */
final class HoleView {
    static final int BURST_TICKS = 56;
    /** Seconds after the spawn at which the point of light goes off. */
    static final float IGNITION = 0.6f;

    Vec3 pos;
    float radius;
    int age;
    int lifetime;
    final float seed = RandomSource.create().nextFloat() * 100;
    private float spin;
    private float previousSpin;

    HoleView(Vec3 pos, float radius, int age, int lifetime) {
        this.pos = pos;
        this.radius = radius;
        this.age = age;
        this.lifetime = lifetime;
    }

    /** Returns false when even the afterglow is over. */
    boolean tick() {
        age++;
        float seconds = age / 20f;
        float collapse = collapse(age);
        previousSpin = spin;
        spin += 0.05f * (1 + 3 * (1 - smooth(seconds / 3)) + 5 * collapse * collapse);
        return age <= lifetime + BURST_TICKS;
    }

    private float collapse(float ticks) {
        return Math.clamp(1 - (lifetime - ticks) / BlackHole.COLLAPSE_TICKS, 0, 1);
    }

    boolean burst() {
        return age >= lifetime;
    }

    /** What the shader needs to know about this moment. */
    Look look(float partial) {
        float ticks = age + partial;
        float seconds = ticks / 20;
        float turn = previousSpin + (spin - previousSpin) * partial;
        if (ticks >= lifetime) {
            float since = (ticks - lifetime) / 20;
            return new Look(0, 0, 0, 0, turn, 0, 0, since, since);
        }
        float collapse = collapse(ticks);

        float grow = seconds < IGNITION ? 0.06f * seconds / IGNITION : 0.06f + 0.94f * overshoot((seconds - IGNITION) / 1.6f);
        float squeeze = 1 - 0.88f * collapse * collapse * collapse;
        float pulse = 1 + 0.025f * (float) Math.sin(seconds * 2.1) + 0.012f * (float) Math.sin(seconds * 5.3);
        // Schwarzschild radius in blocks; the shadow on screen is about 2.6 times this.
        float horizon = radius * 0.5f * grow * squeeze * pulse;

        float ignite = smooth((seconds - 0.9f) / 2.2f);
        float outer = radius * 4.6f * ignite * (1 - 0.6f * collapse * collapse);
        float outerUnits = horizon <= 0.001f ? 0 : Math.min(30, outer / horizon);
        float brightness = ignite * (1 + 1.2f * (1 - smooth((seconds - 1) / 3)) + 1.8f * collapse * collapse);
        float heat = Math.max((1 - smooth((seconds - 1) / 3)) * 0.8f, collapse * collapse);
        float jet = seconds < 2 ? smooth((seconds - IGNITION) / 0.4f) : 1 - smooth((seconds - 2) / 2);
        jet = Math.max(jet, smooth((collapse - 0.25f) / 0.5f));
        float flare = seconds < IGNITION ? smooth(seconds / IGNITION) : (float) Math.exp(-(seconds - IGNITION) * 2.6);
        flare = Math.max(flare, (float) Math.pow(collapse, 6) * 1.2f);
        float wave = seconds >= IGNITION && seconds < IGNITION + 2 ? seconds - IGNITION : -1;
        return new Look(horizon, outerUnits, brightness, heat, turn, jet, flare, wave, -1);
    }

    record Look(float horizon, float outer, float brightness, float heat, float spin, float jet, float flare,
                float wave, float burst) {
    }

    static float smooth(float value) {
        float t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Ease out, running a little past the target and settling back. */
    private static float overshoot(float value) {
        float t = Math.clamp(value, 0, 1) - 1;
        return 1 + t * t * (2.7f * t + 1.7f);
    }
}
