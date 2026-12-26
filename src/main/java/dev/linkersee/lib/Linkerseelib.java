package dev.linkersee.lib;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;

public final class Linkerseelib implements ClientModInitializer {
    private static final float TICK = 0.05f;
    private static final float WARDEN_RANGE = 24;
    private static final float CAVE_MEMORY_SECONDS = 6;
    private static final double BLAST_RANGE = 48;

    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static final Mixer MIXER = new Mixer();
    private static final Channel[] CHANNELS = Channel.values();
    private static final float[] SCALES = new float[CHANNELS.length];
    private static Config config = new Config();
    private static float caveSound;
    private static float blast;
    private static float warden;
    private static int wardenWait;
    private static boolean listening;

    public static void register(Effect effect) {
        EFFECTS.add(effect);
    }

    public static Mixer mixer() {
        return MIXER;
    }

    @Override
    public void onInitializeClient() {
        config = Config.load(FabricLoader.getInstance().getConfigDir().resolve("linkerseelib.json"));
        ClientTickEvents.END_CLIENT_TICK.register(Linkerseelib::tick);
        Cinematic.register();
        CinematicCommands.register();
        ClientLifecycleEvents.CLIENT_STARTED.register(FlameRenderer::createTexture);
    }

    private static void tick(Minecraft client) {
        // The sound manager does not exist yet during mod initialization.
        if (!listening) {
            client.getSoundManager().addListener((sound, events, range) -> heard(sound));
            listening = true;
        }
        LocalPlayer player = client.player;
        if (!config.enabled || player == null || player.isCreative() || player.isSpectator()) {
            MIXER.clear();
            caveSound = 0;
            blast = 0;
            return;
        }
        if (client.isPaused()) return;

        // A warden does not cross its range in a quarter of a second.
        if (--wardenWait <= 0) {
            wardenWait = 5;
            warden = wardenProximity(client, player);
        }
        Signals signals = new Signals(
                1 - player.getFoodData().getFoodLevel() / 20f,
                Math.clamp(1 - player.getAirSupply() / (float) player.getMaxAirSupply(), 0, 1),
                Math.clamp(1 - player.getHealth() / player.getMaxHealth(), 0, 1),
                warden,
                caveSound,
                blast);
        blast = 0;
        caveSound = Math.max(0, caveSound - TICK / CAVE_MEMORY_SECONDS);

        for (Effect effect : EFFECTS) effect.tick(signals, MIXER, TICK);

        float distortion = client.options.screenEffectScale().get().floatValue();
        for (Channel c : CHANNELS) {
            float vanilla = switch (c) {
                case FOCUS, SHAKE -> distortion;
                case FOV_NARROWING -> client.options.fovEffectScale().get().floatValue();
                default -> 1;
            };
            SCALES[c.ordinal()] = config.intensity(c) * vanilla;
        }
        MIXER.commit(SCALES);
    }

    private static void heard(SoundInstance sound) {
        String path = sound.getIdentifier().getPath();
        if (path.equals("ambient.cave")) caveSound = 1;
        LocalPlayer player = Minecraft.getInstance().player;
        if (path.equals("entity.generic.explode") && player != null) {
            double distance = Math.sqrt(player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()));
            blast = Math.max(blast, (float) (1 - distance / BLAST_RANGE));
        }
    }

    private static float wardenProximity(Minecraft client, LocalPlayer player) {
        float nearest = 0;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof Warden) {
                nearest = Math.max(nearest, 1 - entity.distanceTo(player) / WARDEN_RANGE);
            }
        }
        return nearest;
    }
}
