package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.Flames;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** The flame gun of the decontamination crew. Hold to spray. */
final class IncineratorItem extends Item {
    private static final int HOLD = 72000;

    IncineratorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return HOLD;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || user.isUnderWater()) return;
        Flames.spray(server, user, 7, 3);
        int held = HOLD - remaining;
        if (held % 8 == 0) level.playSound(null, user.blockPosition(), SoundEvents.BLAZE_SHOOT, user.getSoundSource(), 0.5f, 0.6f);
        // A full tank is four minutes of fire.
        if (held % 20 == 0) stack.hurtAndBreak(1, user, user.getUsedItemHand());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("item.blackhole.incinerator.tip1")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        lines.accept(Component.translatable("item.blackhole.incinerator.tip2").withStyle(ChatFormatting.GRAY));
    }
}
