package dev.linkersee.lib;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Extra first-person motion for particular items, applied on top of the vanilla hand. */
public final class HeldAnimations {
    /**
     * Moves the item. The origin is where the item sits, so rotations turn it in place; x is to the right,
     * y up, z towards the viewer. {@code side} is 1 for the right hand and -1 for the left.
     */
    public interface Animation {
        void apply(PoseStack pose, ItemStack stack, InteractionHand hand, float partial, int side);
    }

    private static final Map<Item, Animation> ANIMATIONS = new IdentityHashMap<>();

    private HeldAnimations() {
    }

    public static void register(Item item, Animation animation) {
        ANIMATIONS.put(item, animation);
    }

    public static boolean animates(ItemStack stack) {
        return ANIMATIONS.containsKey(stack.getItem());
    }

    public static void apply(PoseStack pose, ItemStack stack, InteractionHand hand, float partial) {
        Animation animation = ANIMATIONS.get(stack.getItem());
        var player = Minecraft.getInstance().player;
        if (animation == null || player == null) return;
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.56f, -0.52f, -0.72f);
        animation.apply(pose, stack, hand, partial, side);
        pose.translate(side * -0.56f, 0.52f, 0.72f);
    }
}
