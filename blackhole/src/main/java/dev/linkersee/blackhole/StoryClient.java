package dev.linkersee.blackhole;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Envelope;
import dev.linkersee.lib.Keypad;
import dev.linkersee.lib.Linkerseelib;
import dev.linkersee.lib.Meter;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** What the player sees and hears of the story: the radiation gauge, the alarm, notes and the code pad. */
final class StoryClient {
    private static final SoundEvent WHISPER = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("blackhole", "whisper"));

    private static float exposure;
    private static boolean alarm;
    private static int heard;
    private static int ticks;
    private static int whisperAt;

    private StoryClient() {
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(LabSync.Exposure.TYPE, (sync, context) -> {
            exposure = sync.level();
            alarm = sync.alarm();
            heard = ticks;
        });
        ClientPlayNetworking.registerGlobalReceiver(LabSync.Note.TYPE, (note, context) -> read(note));
        ClientPlayNetworking.registerGlobalReceiver(LabSync.AskCode.TYPE, (ask, context) -> {
            BlockPos pos = BlockPos.of(ask.pos());
            Keypad.open(Component.translatable("blackhole.keypad"),
                    code -> ClientPlayNetworking.send(new LabSync.EnterCode(pos.asLong(), code)));
        });
        ClientTickEvents.END_CLIENT_TICK.register(StoryClient::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("blackhole", "exposure"),
                (graphics, delta) -> gauge(graphics));
        var dirt = new Envelope(1.5f, 0.5f, 2.5f);
        var siren = new Envelope(0.2f, 0.2f, 0.4f);
        Linkerseelib.register((signals, mixer, dt) -> {
            float sick = dirt.update(Math.clamp((exposure - 30) / 70, 0, 1), dt);
            mixer.request(Channel.NOISE, sick * 0.7f);
            mixer.request(Channel.WARP, sick * sick * 0.6f);
            mixer.request(Channel.DESATURATION, sick * 0.5f);
            // A red beat from the lights of the alarm.
            float beat = siren.update(alarm && ticks / 15 % 2 == 0 ? 1 : 0, dt);
            mixer.request(Channel.REDNESS, beat * 0.22f);
        });
    }

    static float exposure() {
        return exposure;
    }

    static boolean alarm() {
        return alarm;
    }

    private static void tick(Minecraft minecraft) {
        ticks++;
        // The server speaks twice a second; silence means another world.
        if (minecraft.level == null || ticks - heard > 60) {
            exposure = 0;
            alarm = false;
        }
        if (minecraft.player == null || exposure < 40 || ticks < whisperAt) return;
        var random = minecraft.level.getRandom();
        whisperAt = ticks + 60 + random.nextInt(Math.max(20, 200 - (int) exposure));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(WHISPER, 0.8f + random.nextFloat() * 0.35f,
                Math.min(1, exposure / 110)));
    }

    private static void gauge(GuiGraphicsExtractor graphics) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || exposure < 1) return;
        int colour = exposure >= 70 ? 0xFFE8452C : exposure >= 40 ? 0xFFF2C230 : 0xFF5BD14A;
        Meter.draw(graphics, minecraft.font, 8, 8, exposure / 100, colour,
                Component.translatable("blackhole.exposure", (int) exposure));
    }

    private static void read(LabSync.Note note) {
        List<Component> pages = new ArrayList<>();
        for (int page = 1; page <= 2; page++) {
            String key = "blackhole.note." + note.number() + "." + page;
            if (net.minecraft.client.resources.language.I18n.exists(key)) pages.add(Component.translatable(key, note.code()));
        }
        Minecraft.getInstance().gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
    }
}
