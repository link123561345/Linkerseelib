package dev.linkersee.lib;

/** Called once per client tick while the player can be affected. */
public interface Effect {
    void tick(Signals signals, Mixer mixer, float dt);
}
