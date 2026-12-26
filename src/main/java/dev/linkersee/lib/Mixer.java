package dev.linkersee.lib;

import java.util.Arrays;

/** Combines requests from all effects. The strongest request wins, so effects never stack past a cap. */
public final class Mixer {
    private static final Channel[] CHANNELS = Channel.values();
    private static final int SIZE = CHANNELS.length;
    private final float[] pending = new float[SIZE];
    private final float[] previous = new float[SIZE];
    private final float[] current = new float[SIZE];

    public void request(Channel channel, float amount) {
        int i = channel.ordinal();
        pending[i] = Math.max(pending[i], amount);
    }

    /** Ends a tick. Scales are per-channel user intensity. */
    void commit(float[] scales) {
        System.arraycopy(current, 0, previous, 0, SIZE);
        for (Channel c : CHANNELS) {
            int i = c.ordinal();
            current[i] = Math.clamp(pending[i], 0, c.cap) * Math.clamp(scales[i], 0, 1);
        }
        Arrays.fill(pending, 0);
    }

    void clear() {
        Arrays.fill(pending, 0);
        Arrays.fill(previous, 0);
        Arrays.fill(current, 0);
    }

    public float value(Channel channel) {
        return current[channel.ordinal()];
    }

    /** Interpolated between ticks, for per-frame use. */
    public float value(Channel channel, float partialTick) {
        int i = channel.ordinal();
        return previous[i] + (current[i] - previous[i]) * partialTick;
    }
}
