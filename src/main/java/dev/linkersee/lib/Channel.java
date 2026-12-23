package dev.linkersee.lib;

/** What an effect can ask for. Values are 0..1; the cap limits what reaches the screen. */
public enum Channel {
    DESATURATION(0.85f),
    FOCUS(1.0f),
    FOV_NARROWING(0.25f),
    SHAKE(0.6f),
    LIGHT_FLICKER(0.5f),
    REDNESS(1.0f),
    NOISE(1.0f),
    VHS(1.0f),
    PULSE(1.0f),
    WARP(1.0f),
    /** Lowers the volume of the game world. */
    MUFFLE(0.75f);

    public final float cap;

    Channel(float cap) {
        this.cap = cap;
    }
}
