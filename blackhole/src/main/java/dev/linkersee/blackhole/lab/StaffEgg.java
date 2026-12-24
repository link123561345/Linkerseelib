package dev.linkersee.blackhole.lab;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A spawn egg that says who is inside. */
final class StaffEgg extends SpawnEggItem {
    private final String description;

    StaffEgg(Properties properties, String mob) {
        super(properties);
        this.description = "entity.blackhole." + mob + ".description";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable(description).withStyle(ChatFormatting.GRAY));
    }
}
