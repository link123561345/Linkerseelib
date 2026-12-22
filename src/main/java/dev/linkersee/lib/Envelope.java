package dev.linkersee.lib;

/** Attack, hold and release smoothing that behaves the same at any update rate. */
public final class Envelope {
    private final float attack;
    private final float hold;
    private final float release;
    private float value;
    private float held;

    /** All arguments are seconds; attack and release are exponential time constants. */
    public Envelope(float attack, float hold, float release) {
        this.attack = attack;
        this.hold = hold;
        this.release = release;
    }

    public float update(float target, float dt) {
        if (target >= value) {
            held = hold;
            value = approach(target, attack, dt);
        } else if (held > 0) {
            held -= dt;
        } else {
            value = approach(target, release, dt);
        }
        // Exponential decay never reaches zero, and inactive effects must cost nothing.
        if (target == 0 && value < 0.001f) value = 0;
        return value;
    }

    public float value() {
        return value;
    }

    private float approach(float target, float tau, float dt) {
        if (tau <= 0) return target;
        return value + (target - value) * (float) (1 - Math.exp(-dt / tau));
    }
}
