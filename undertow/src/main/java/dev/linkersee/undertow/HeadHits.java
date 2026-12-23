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

    private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (Mark mark : MARKS) {
            float age = Math.min(mark.life, mark.age + delta.getGameTimeDeltaPartialTick(false));
            float progress = age / mark.life;
            int alpha = (int) (255 * Math.min(1, (1 - progress) * 3));
            if (alpha < 8) continue;
            int color = alpha << 24 | 0xFFFFFF;
            if (mark.texture == ARROW) {
                int size = (int) (height * 0.55f);
                int x = mark.mirrored ? 0 : width - size;
                blit(graphics, ARROW, x, (int) (height * mark.y) - size / 2, size, size, mark.mirrored, color);
            } else {
                int size = (int) (height * 0.6f);
                // Slides faster at first, then creeps, and stretches as it goes.
                float slide = 1 - (1 - progress) * (1 - progress);
                int x = (int) (width * mark.x) - size / 2;
                int y = (int) (height * (mark.y + slide * 0.45f)) - size / 2;
                blit(graphics, mark.texture, x, y, size, (int) (size * (1 + slide * 0.3f)), mark.mirrored, color);
            }
        }
    }

    private static void blit(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int w, int h,
                             boolean mirrored, int color) {
        // A negative region width samples the texture right to left.
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, mirrored ? 256 : 0, 0, w, h,
                mirrored ? -256 : 256, 256, 256, 256, color);
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("undertow", "textures/" + name + ".png");
    }
}
