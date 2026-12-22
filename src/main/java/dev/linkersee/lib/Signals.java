package dev.linkersee.lib;

/** Player state, all 0..1, where 1 means the most stressful. */
public record Signals(float hunger, float airLoss, float injury, float warden, float caveSound, float blast) {
}
