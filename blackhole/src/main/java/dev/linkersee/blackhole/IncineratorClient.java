package dev.linkersee.blackhole;

import com.mojang.math.Axis;
import dev.linkersee.blackhole.lab.IncineratorItem;
import dev.linkersee.blackhole.lab.LabMobs;
import dev.linkersee.lib.Cinematic;
import dev.linkersee.lib.FlameRenderer;
import dev.linkersee.lib.HeldAnimations;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What the player sees of the incinerator: its fire, how it moves in the hand and the canister gauge. */
final class IncineratorClient {
    private static final float DRAW_TICKS = 16;
    private static final float RELOAD_TICKS = 30;

    private static int ticks;
    private static int drawnAt;
    private static int reloadedAt = -100;
    private static int lastFuel = -1;
    private static float firing;
    private static float previousFiring;
    private static boolean held;
    private static int spare;
    /** Who is spraying, found once a tick so that no frame has to walk every entity. */
    private static final java.util.List<LivingEntity> SPRAYING = new java.util.ArrayList<>();

    private IncineratorClient() {
    }

    static void register() {
        FlameRenderer.register(IncineratorClient::jets);
        HeldAnimations.register(LabMobs.INCINERATOR, (pose, stack, hand, partial, side) -> {
            if (hand != InteractionHand.MAIN_HAND) return;
            float time = ticks + partial;
            // Pulled up from the hip, swinging a little past level before it settles.
            float draw = Math.clamp((time - drawnAt) / DRAW_TICKS, 0, 1);
            float left = (1 - draw) * (1 - draw);
            float settle = (float) Math.sin(draw * Math.PI * 2.5) * (1 - draw) * draw;
            pose.translate(side * 0.18f * left, -0.55f * left, 0.12f * left);
            pose.rotateDegrees(Axis.XP, -48 * left + 14 * settle);
            pose.rotateDegrees(Axis.ZP, side * (-55 * left + 10 * settle));

            // Breathing, and now and then a tilt to check the tank.
            float breath = (float) Math.sin(time * 0.09f);
            pose.translate(0, 0.008f * breath, 0);
            pose.rotateDegrees(Axis.XP, 0.7f * breath);
            float look = window(time % 170, 120, 165) * draw;
            pose.rotateDegrees(Axis.ZP, side * 13 * look);
            pose.rotateDegrees(Axis.YP, side * 10 * look);

            float power = previousFiring + (firing - previousFiring) * partial;
            pose.translate(side * -0.05f * power + 0.006f * (float) Math.sin(time * 4.1f) * power,
                    0.02f * power + 0.006f * (float) Math.sin(time * 5.3f) * power, 0.09f * power);
            pose.rotateDegrees(Axis.XP, 3 * power + 0.8f * (float) Math.sin(time * 3.7f) * power);

            // Loading: the gun drops and rolls over, the canister slams home, it comes back up.
            float reload = (time - reloadedAt) / RELOAD_TICKS;
            if (reload >= 0 && reload < 1) {
                float down = window(reload * 100, 0, 100);
                float jolt = window(reload * 100, 55, 72);
                pose.translate(side * -0.12f * down, -0.2f * down - 0.05f * jolt, 0.05f * down);
                pose.rotateDegrees(Axis.ZP, side * 58 * down + side * 9 * jolt);
                pose.rotateDegrees(Axis.XP, 22 * down - 12 * jolt);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(IncineratorClient::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("blackhole", "fuel"),
                (graphics, delta) -> gauge(graphics));
    }

    private static boolean spraying(LivingEntity user) {
        return user.isUsingItem() && user.getUseItem().getItem() == LabMobs.INCINERATOR;
    }

    private static int spare(net.minecraft.world.entity.player.Player player) {
        int count = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (item.getItem() == LabMobs.CANISTER) count += item.getCount();
        }
        return count;
    }

    /** 0 outside {@code from..to}, rising smoothly to 1 in the middle. */
    private static float window(float at, float from, float to) {
        if (at <= from || at >= to) return 0;
        float t = (at - from) / (to - from);
        float edge = Math.min(1, Math.min(t, 1 - t) * 3.5f);
        return edge * edge * (3 - 2 * edge);
    }

    private static void tick(Minecraft minecraft) {
        var player = minecraft.player;
        if (player == null) {
            SPRAYING.clear();
            return;
        }
        if (minecraft.isPaused()) return;
        ticks++;
        SPRAYING.clear();
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity user && spraying(user)) SPRAYING.add(user);
        }
        ItemStack stack = player.getMainHandItem();
        boolean holding = stack.getItem() == LabMobs.INCINERATOR;
        if (holding && !held) {
            drawnAt = ticks;
            spare = spare(player);
            lastFuel = -1;
        }
        held = holding;
        int fuel = holding ? IncineratorItem.fuel(stack) : -1;
        // The tank filling up is what a reload looks like from here.
        if (lastFuel >= 0 && fuel > lastFuel) reloadedAt = ticks;
        lastFuel = fuel;
        previousFiring = firing;
        boolean spraying = holding && spraying(player);
        if (holding && ticks % 5 == 0) spare = spare(player);
        firing = Math.clamp(firing + (spraying ? 0.34f : -0.2f), 0, 1);
    }

    private static void jets(Minecraft minecraft, float partial, java.util.function.Consumer<FlameRenderer.Jet> out) {
        for (LivingEntity user : SPRAYING) {
            if (user.level() != minecraft.level || user.isRemoved() || !spraying(user) || user.isUnderWater()) continue;
            Vec3 eye = user.getEyePosition(partial);
            Vec3 way = user.getViewVector(partial);
            Vec3 right = way.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 up = right.cross(way);
            boolean own = user == minecraft.player && minecraft.options.getCameraType().isFirstPerson() && !Cinematic.playing();
            // Where the muzzle is on screen in first person, and in the hands of a body otherwise.
            Vec3 muzzle = own ? eye.add(way.scale(0.95)).add(right.scale(0.3)).add(up.scale(-0.2))
                    : eye.add(way.scale(0.95)).add(right.scale(0.2)).add(up.scale(-0.45));
            out.accept(new FlameRenderer.Jet(user.getId(), muzzle, own ? way.add(right.scale(-0.04)).add(up.scale(0.025)) : way,
                    user instanceof net.minecraft.world.entity.player.Player ? 6.5f : 5.5f));
        }
    }

    /** A canister in the top right corner, filled as far as the tank is. */
    private static void gauge(GuiGraphicsExtractor graphics) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null) return;
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() != LabMobs.INCINERATOR) stack = player.getOffhandItem();
        if (stack.getItem() != LabMobs.INCINERATOR) return;
        int fuel = IncineratorItem.fuel(stack);
        int x = graphics.guiWidth() - 30;
        // Below the row or two of status effect icons.
        int y = player.getActiveEffects().isEmpty() ? 8 : 56;
        boolean blink = fuel < 15 && (ticks / 6) % 2 == 0;
        int rim = blink ? 0xFFFF4030 : 0xFFD8DCE0;
        int liquid = fuel > 60 ? 0xFF5BD14A : fuel > 25 ? 0xFFF2C230 : 0xFFE8452C;

        graphics.fill(x + 6, y, x + 12, y + 3, 0xFF8A9096);
        graphics.fill(x + 4, y + 3, x + 14, y + 6, 0xFFB4BAC0);
        graphics.fill(x + 1, y + 6, x + 17, y + 36, rim);
        graphics.fill(x, y + 8, x + 18, y + 34, rim);
        graphics.fill(x + 2, y + 8, x + 16, y + 34, 0xFF15171A);
        int level = Math.round(26 * fuel / (float) IncineratorItem.TANK);
        if (fuel > 0 && level == 0) level = 1;
        graphics.fill(x + 2, y + 34 - level, x + 16, y + 34, liquid);
        if (level > 1) graphics.fill(x + 2, y + 34 - level, x + 16, y + 35 - level, 0xFFFFF4B0);
        graphics.fill(x + 3, y + 9, x + 5, y + 33, 0x40FFFFFF);
        for (int mark = 1; mark < 4; mark++) graphics.fill(x + 12, y + 8 + mark * 26 / 4, x + 16, y + 9 + mark * 26 / 4, 0x80FFFFFF);

        String text = fuel + "%";
        graphics.text(minecraft.font, text, x + 9 - minecraft.font.width(text) / 2, y + 39, fuel == 0 ? 0xFFFF5040 : 0xFFFFFFFF);
        String count = "x" + spare;
        graphics.text(minecraft.font, count, x - 4 - minecraft.font.width(count), y + 17, 0xFFC8CCD0);
    }
}
