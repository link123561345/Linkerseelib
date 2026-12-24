package dev.linkersee.blackhole;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** A sound at the hole. The hum loops, swells in, rises as the hole collapses and ends with it. */
final class HoleSound extends AbstractTickableSoundInstance {
    private final HoleView hole;

    private HoleSound(String name, HoleView hole, boolean loop) {
        super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("blackhole", name)),
                SoundSource.AMBIENT, RandomSource.create());
        this.hole = loop ? hole : null;
        this.x = hole.pos.x;
        this.y = hole.pos.y;
        this.z = hole.pos.z;
        // A volume above 1 only widens the range.
        this.volume = loop ? 0.05f : Math.max(1, hole.radius * (name.equals("burst") ? 4 : 2.5f));
        this.looping = loop;
    }

    static HoleSound once(String name, HoleView hole) {
        return new HoleSound(name, hole, false);
    }

    static HoleSound hum(HoleView hole) {
        return new HoleSound("loop", hole, true);
    }

    @Override
    public void tick() {
        if (hole == null) return;
        if (hole.burst() || !BlackHoleClient.holes().contains(hole)) {
            stop();
            return;
        }
        float collapse = Math.clamp(1 - (hole.lifetime - hole.age) / (float) BlackHole.COLLAPSE_TICKS, 0, 1);
        volume = Math.max(1, hole.radius * 2) * HoleView.smooth((hole.age - 20) / 40f);
        // The drone climbs as the listener gets closer.
        var player = Minecraft.getInstance().player;
        float near = player == null ? 0 : (float) Math.clamp(1 - player.position().distanceTo(hole.pos) / 16, 0, 1);
        pitch = 0.8f + 0.35f * near + collapse * collapse * 0.9f;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
