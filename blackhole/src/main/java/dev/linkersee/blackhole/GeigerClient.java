package dev.linkersee.blackhole;

import dev.linkersee.blackhole.lab.Echo;
import dev.linkersee.blackhole.lab.LabGear;
import dev.linkersee.lib.Meter;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The radiation counter in the hand: it clicks faster, and points, the closer the trouble is. */
final class GeigerClient {
    private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

    private static float reading;
    private static Component label;

    private GeigerClient() {
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(GeigerClient::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("blackhole", "geiger"),
                (graphics, delta) -> draw(graphics));
    }

    private static void tick(Minecraft minecraft) {
        var player = minecraft.player;
        if (player == null || minecraft.level == null
                || !player.getMainHandItem().is(LabGear.GEIGER) && !player.getOffhandItem().is(LabGear.GEIGER)) {
            label = null;
            reading = 0;
            return;
        }
        if (minecraft.isPaused()) return;
        float found = StoryClient.exposure() * 0.05f;
        float strongest = 0;
        Vec3 source = null;
        for (HoleView hole : BlackHoleClient.holes()) {
            double reach = Math.max(hole.radius * 40, 40);
            float here = (float) Math.max(0, 1 - player.position().distanceTo(hole.pos) / reach) * 8;
            found += here;
            if (here > strongest) {
                strongest = here;
                source = hole.pos;
            }
        }
        for (Echo echo : minecraft.level.getEntitiesOfClass(Echo.class, player.getBoundingBox().inflate(24))) {
            float here = Math.max(0, 1 - echo.distanceTo(player) / 24) * 6;
            found += here;
            if (here > strongest) {
                strongest = here;
                source = echo.position();
            }
        }
        var random = minecraft.level.getRandom();
        float wanted = 0.12f + found + random.nextFloat() * 0.04f;
        reading += (wanted - reading) * 0.2f;
        if (random.nextFloat() < Math.min(0.9f, reading * 0.14f)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(),
                    1.7f + random.nextFloat() * 0.3f, 0.35f));
        }
        String arrow = "";
        if (source != null) {
            double yaw = Math.toDegrees(Math.atan2(-(source.x - player.getX()), source.z - player.getZ()));
            float turn = Mth.wrapDegrees((float) yaw - player.getYRot());
            arrow = " " + ARROWS[Math.floorMod(Math.round(turn / 45), 8)];
        }
        label = Component.translatable("blackhole.geiger", String.format("%.2f", reading)).append(arrow);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (label == null) return;
        var minecraft = Minecraft.getInstance();
        int colour = reading >= 4 ? 0xFFE8452C : reading >= 1 ? 0xFFF2C230 : 0xFF5BD14A;
        // Below the dose gauge, which keeps the corner.
        Meter.draw(graphics, minecraft.font, 8, 30, reading / 8, colour, label);
    }
}
