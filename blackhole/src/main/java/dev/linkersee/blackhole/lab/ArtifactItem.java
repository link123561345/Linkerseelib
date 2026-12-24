package dev.linkersee.blackhole.lab;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** The reward. It does nothing yet. */
final class ArtifactItem extends Item {
    ArtifactItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("item.blackhole.hole_artifact.tip1")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        lines.accept(Component.translatable("item.blackhole.hole_artifact.tip2").withStyle(ChatFormatting.GRAY));
    }
}
