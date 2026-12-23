package dev.linkersee.blackhole;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Envelope;
import dev.linkersee.lib.Linkerseelib;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;

/** The hole announces itself through its hum, so no custom network packet is needed. */
public final class BlackHoleClient implements ClientModInitializer {
    private final Envelope pull = new Envelope(0.6f, 1.2f, 1.2f);
    private float heard;
    private int heardTicks;
    private boolean listening;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!listening) {
                client.getSoundManager().addListener((sound, events, range) -> hear(sound));
                listening = true;
            }
            if (heardTicks > 0 && --heardTicks == 0) heard = 0;
        });
        Linkerseelib.register((signals, mixer, dt) -> {
            float amount = pull.update(heard, dt);
            mixer.request(Channel.WARP, amount);
            mixer.request(Channel.FOV_NARROWING, amount * 0.15f);
            mixer.request(Channel.SHAKE, amount * 0.5f);
            mixer.request(Channel.MUFFLE, amount * 0.6f);
        });
    }

    private void hear(SoundInstance sound) {
        var player = Minecraft.getInstance().player;
        if (player == null || !sound.getIdentifier().toString().equals("blackhole:hum")) return;
        double distance = Math.sqrt(player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()));
        heard = (float) Math.clamp(1 - distance / 24, 0, 1);
        heardTicks = 24;
    }
}
