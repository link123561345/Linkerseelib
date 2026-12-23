package dev.linkersee.undertow;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The server does not say where a projectile hit, so the client checks whether
 * its path crosses the player's head.
 */
public final class HeadHits {
    private static final int SPLAT_TICKS = 100;
    private static final int ARROW_TICKS = 300;
    private static final Identifier EGG = texture("egg");
    private static final Identifier SNOW = texture("snow");
    private static final Identifier ARROW = texture("arrow");

    private static final List<Mark> MARKS = new ArrayList<>();
    private static final Set<Integer> SEEN = new HashSet<>();

    private static final class Mark {
        final Identifier texture;
        final float x;
        final float y;
        final boolean mirrored;
        final int life;
        int age;

        Mark(Identifier texture, float x, float y, boolean mirrored, int life) {
            this.texture = texture;
            this.x = x;
            this.y = y;
            this.mirrored = mirrored;
            this.life = life;
        }
    }

    static void register(Tuning tuning) {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client, tuning));
        // A projectile can be removed by the server before the tick check sees it arrive.
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> check(Minecraft.getInstance(), entity, tuning));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("undertow", "head_hits"), HeadHits::draw);
    }

    /** For tests. */
    public static boolean showing(String name) {
        return MARKS.stream().anyMatch(mark -> mark.texture.getPath().endsWith(name + ".png"));
    }

    private static void tick(Minecraft client, Tuning tuning) {
        LocalPlayer player = client.player;
        if (player == null || player.isCreative() || player.isSpectator()) {
            MARKS.clear();
            SEEN.clear();
            return;
        }
        if (client.isPaused()) return;
        for (Entity entity : client.level.entitiesForRendering()) check(client, entity, tuning);
        MARKS.removeIf(mark -> ++mark.age > mark.life
                || mark.texture == ARROW && mark.age > 20 && player.getArrowCount() == 0);
    }

    private static void check(Minecraft client, Entity entity, Tuning tuning) {
        boolean arrow = entity instanceof AbstractArrow;
        if (!arrow && !(entity instanceof ThrownEgg) && !(entity instanceof Snowball)) return;
        LocalPlayer player = client.player;
        // The age check skips the player's own throws, which start inside the head.
        if (player == null || player.isCreative() || player.isSpectator() || entity.tickCount < 3) return;
        Vec3 motion = entity.getDeltaMovement();
        if (motion.lengthSqr() < 0.04 || SEEN.contains(entity.getId())) return;

        Vec3 from = entity.position();
        AABB head = AABB.ofSize(player.getEyePosition(), 0.8, 0.65, 0.8);
        if (!head.contains(from) && head.clip(from, from.add(motion)).isEmpty()) return;
        SEEN.add(entity.getId());

        var random = ThreadLocalRandom.current();
        if (arrow) {
            // Which side of the view the arrow came from.
            double yaw = Math.toRadians(player.getYRot());
            double fromRight = -motion.x * -Math.cos(yaw) + -motion.z * -Math.sin(yaw);
            MARKS.add(new Mark(ARROW, 0, random.nextFloat(0.25f, 0.6f), fromRight < 0, ARROW_TICKS));
            Sounds.play("arrow_hit", tuning.hitVolume);
        } else {
            boolean egg = entity instanceof ThrownEgg;
            MARKS.add(new Mark(egg ? EGG : SNOW, random.nextFloat(0.2f, 0.8f), random.nextFloat(0.15f, 0.45f),
                    random.nextBoolean(), SPLAT_TICKS));
            Sounds.play(egg ? "splat_egg" : "splat_snow", tuning.hitVolume);
        }
    }

    private static final int TEXTURE = 32;

    private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // One texture pixel is a whole number of GUI pixels, and everything moves on that grid.
        int cell = Math.max(1, Math.round(height * 0.6f / TEXTURE));
        int size = cell * TEXTURE;
        for (Mark mark : MARKS) {
            float progress = Math.min(1, (float) mark.age / mark.life);
            // Fades in a few hard steps.
            int steps = (int) Math.ceil(Math.min(1, (1 - progress) * 3) * 4);
            if (steps <= 0) continue;
            int color = steps * 255 / 4 << 24 | 0xFFFFFF;
            boolean arrow = mark.texture == ARROW;
            // Slides faster at first, then creeps.
            float slide = arrow ? 0 : 1 - (1 - progress) * (1 - progress);
            int x = arrow ? (mark.mirrored ? 0 : width - size) : (int) (width * mark.x) - size / 2;
            int y = (int) (height * (mark.y + slide * 0.45f)) - size / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, mark.texture, snap(x, cell), snap(y, cell),
                    mark.mirrored ? TEXTURE : 0, 0, size, size,
                    // A negative region width samples the texture right to left.
                    mark.mirrored ? -TEXTURE : TEXTURE, TEXTURE, TEXTURE, TEXTURE, color);
        }
    }

    private static int snap(int value, int cell) {
        return Math.floorDiv(value, cell) * cell;
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("undertow", "textures/" + name + ".png");
    }
}
