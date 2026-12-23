package dev.linkersee.blackhole;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Envelope;
import dev.linkersee.lib.Linkerseelib;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Keeps the holes the server told us about, ages them, and plays what each moment sounds like. */
public final class BlackHoleClient implements ClientModInitializer {
    private static final Map<Integer, HoleView> HOLES = new LinkedHashMap<>();
    private static ClientLevel level;

    private final Envelope pull = new Envelope(0.4f, 0.6f, 1.2f);
    private float pressure;

    static Collection<HoleView> holes() {
        return HOLES.values();
    }

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(HoleSync.TYPE, (sync, context) -> receive(sync));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientLifecycleEvents.CLIENT_STARTED.register(HoleRenderer::createTexture);
        Linkerseelib.register((signals, mixer, dt) -> {
            float amount = pull.update(pressure, dt);
            mixer.request(Channel.FOV_NARROWING, amount * 0.15f);
            mixer.request(Channel.SHAKE, amount * 0.6f);
            mixer.request(Channel.MUFFLE, amount * 0.55f);
        });
    }

    private static void receive(HoleSync sync) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            HOLES.clear();
            level = minecraft.level;
        }
        if (sync.lifetime() <= 0) {
            HOLES.remove(sync.id());
            return;
        }
        var pos = new Vec3(sync.x(), sync.y(), sync.z());
        HoleView hole = HOLES.get(sync.id());
        if (hole == null) {
            hole = new HoleView(pos, sync.radius(), sync.age(), sync.lifetime());
            HOLES.put(sync.id(), hole);
            if (sync.age() < 10) minecraft.getSoundManager().play(HoleSound.once("spawn", hole));
            minecraft.getSoundManager().play(HoleSound.hum(hole));
        } else if (Math.abs(hole.age - sync.age()) > 4) {
            hole.age = sync.age();
        }
    }

    private void tick(Minecraft minecraft) {
        if (minecraft.level != level) {
            HOLES.clear();
            level = minecraft.level;
        }
        pressure = 0;
        if (minecraft.isPaused() || minecraft.player == null) return;
        var iterator = HOLES.values().iterator();
        while (iterator.hasNext()) {
            HoleView hole = iterator.next();
            boolean alive = hole.tick();
            if (hole.age == hole.lifetime - BlackHole.COLLAPSE_TICKS) {
                minecraft.getSoundManager().play(HoleSound.once("collapse", hole));
            }
            if (hole.age == hole.lifetime) minecraft.getSoundManager().play(HoleSound.once("burst", hole));
            if (!alive) {
                iterator.remove();
                continue;
            }
            double distance = minecraft.player.position().distanceTo(hole.pos);
            float near = (float) Math.clamp(1 - distance / (hole.radius * 14), 0, 1);
            float collapse = Math.clamp(1 - (hole.lifetime - hole.age) / (float) BlackHole.COLLAPSE_TICKS, 0, 1);
            float strength = hole.burst()
                    ? (float) Math.exp(-(hole.age - hole.lifetime) / 14f) * Math.min(1, near * 3)
                    : near * (0.35f + 0.65f * collapse) * HoleView.smooth(hole.age / 40f);
            pressure = Math.max(pressure, strength);
        }
    }
}
