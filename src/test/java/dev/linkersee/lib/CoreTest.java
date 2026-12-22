package dev.linkersee.lib;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class CoreTest {
    @Test
    void envelopeDoesNotDependOnUpdateRate() {
        Envelope slow = new Envelope(1, 0, 1);
        Envelope fast = new Envelope(1, 0, 1);
        for (int i = 0; i < 20; i++) slow.update(1, 0.05f);
        for (int i = 0; i < 100; i++) fast.update(1, 0.01f);
        assertEquals(slow.value(), fast.value(), 1e-4);
    }

    @Test
    void envelopeHoldsThenReleasesToZero() {
        Envelope e = new Envelope(0, 1, 0.1f);
        e.update(1, 0.05f);
        assertEquals(1, e.update(0, 0.5f));
        for (int i = 0; i < 100; i++) e.update(0, 0.05f);
        assertEquals(0, e.value());
    }

    @Test
    void mixerTakesStrongestRequestAndAppliesCapAndScale() {
        Mixer mixer = new Mixer();
        float[] scales = new float[Channel.values().length];
        Arrays.fill(scales, 0.5f);
        mixer.request(Channel.DESATURATION, 0.2f);
        mixer.request(Channel.DESATURATION, 5);
        mixer.commit(scales);
        assertEquals(Channel.DESATURATION.cap * 0.5f, mixer.value(Channel.DESATURATION), 1e-6);
        mixer.commit(scales);
        assertEquals(0, mixer.value(Channel.DESATURATION));
    }
}
