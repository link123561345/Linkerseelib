package dev.linkersee.blackhole;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.linkersee.blackhole.lab.LabBlocks;
import dev.linkersee.blackhole.lab.LabGear;
import dev.linkersee.blackhole.lab.LabMobs;
import dev.linkersee.lib.HeldAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;

/** Small movements that keep the laboratory's things from sitting dead still in the hand. */
final class HandLife {
    private HandLife() {
    }

    static void register() {
        // The pearl floats over the palm and turns.
        HeldAnimations.register(LabBlocks.ARTIFACT, (pose, stack, hand, partial, side) -> {
            float t = time(partial);
            pose.translate(0, 0.06f + 0.025f * (float) Math.sin(t * 0.11f), 0);
            pose.rotateDegrees(Axis.YP, side * 16 * (float) Math.sin(t * 0.045f));
            pose.rotateDegrees(Axis.ZP, 7 * (float) Math.sin(t * 0.07f));
        });
        // The stone beats twice and rests, like something with a pulse.
        HeldAnimations.register(LabGear.MYSTERY_STONE, (pose, stack, hand, partial, side) -> {
            float t = time(partial) % 36;
            float beat = bump(t, 0, 6) + 0.7f * bump(t, 8, 6);
            pose.translate(0, 0.012f * beat, 0);
            pose.scale(1 + 0.07f * beat, 1 + 0.07f * beat, 1 + 0.07f * beat);
        });
        // The flask is under pressure.
        HeldAnimations.register(LabGear.DEACTIVATOR, (pose, stack, hand, partial, side) -> {
            float t = time(partial);
            float fizz = bump(t % 90, 0, 16);
            pose.translate(0.006f * (float) Math.sin(t * 2.9f) * fizz, 0.008f * (float) Math.sin(t * 0.1f), 0);
            pose.rotateDegrees(Axis.ZP, 6 * fizz * (float) Math.sin(t * 1.7f));
        });
        // A card is turned over now and then to read the back.
        for (Item card : new Item[] {LabGear.BLUE_CARD, LabGear.YELLOW_CARD, LabGear.RED_CARD}) {
            HeldAnimations.register(card, (pose, stack, hand, partial, side) -> {
                float t = time(partial);
                flip(pose, side, t % 160, 110);
                pose.rotateDegrees(Axis.ZP, 2.5f * (float) Math.sin(t * 0.08f));
            });
        }
        // The goggles swing by the strap; the canister is weighed in the hand.
        HeldAnimations.register(LabGear.GOGGLES, (pose, stack, hand, partial, side) ->
                pose.rotateDegrees(Axis.ZP, 6 * (float) Math.sin(time(partial) * 0.09f)));
        HeldAnimations.register(LabMobs.CANISTER, (pose, stack, hand, partial, side) -> {
            float toss = bump(time(partial) % 120, 80, 14);
            pose.translate(0, 0.09f * toss, 0);
            pose.rotateDegrees(Axis.ZP, side * -12 * toss);
        });
    }

    private static float time(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() % 72000 + partial;
    }

    /** Up and down again, once, between {@code from} and {@code from + length}. */
    private static float bump(float at, float from, float length) {
        float t = (at - from) / length;
        return t <= 0 || t >= 1 ? 0 : (float) Math.sin(t * Math.PI);
    }

    private static void flip(PoseStack pose, int side, float at, float from) {
        float t = Math.clamp((at - from) / 24, 0, 1);
        if (t <= 0 || t >= 1) return;
        float eased = t * t * (3 - 2 * t);
        pose.translate(0, 0.05f * (float) Math.sin(t * Math.PI), 0);
        pose.rotateDegrees(Axis.YP, side * 360 * eased);
    }
}
