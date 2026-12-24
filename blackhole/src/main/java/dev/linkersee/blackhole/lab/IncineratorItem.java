package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.Flames;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

/**
 * The flame gun of the decontamination crew. Hold to spray. Its durability bar is the fuel in the loaded
 * canister: use it empty, or sneak and use it, to load a fresh one. Staff never run dry.
 */
public final class IncineratorItem extends Item {
    public static final int TANK = 100;
    private static final int HOLD = 72000;
    private static final int TICKS_PER_UNIT = 5;
    private static final int RELOAD_TICKS = 30;

    IncineratorItem(Properties properties) {
        super(properties);
    }

    /** 0..100. */
    public static int fuel(ItemStack stack) {
        return Math.clamp(TANK - stack.getDamageValue(), 0, TANK);
    }

    public static void setFuel(ItemStack stack, int fuel) {
        stack.setDamageValue(TANK - Math.clamp(fuel, 0, TANK));
    }

    private static ItemStack canister(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() == LabMobs.CANISTER) return stack;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean free = player.getAbilities().instabuild;
        if (!free && (fuel(stack) == 0 || player.isShiftKeyDown() && fuel(stack) < TANK)) {
            ItemStack spare = canister(player);
            if (!spare.isEmpty()) {
                if (!level.isClientSide()) {
                    spare.shrink(1);
                    setFuel(stack, TANK);
                    level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1, 0.7f);
                }
                player.getCooldowns().addCooldown(stack, RELOAD_TICKS);
                return InteractionResult.SUCCESS;
            }
            if (fuel(stack) == 0) {
                if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                    server.sendOverlayMessage(Component.translatable("item.blackhole.incinerator.empty"));
                }
                return InteractionResult.FAIL;
            }
        }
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

    /** Fuel going down must not make the hand dip as if the item had been swapped. */
    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack before, ItemStack after) {
        return false;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        boolean uses = user instanceof Player player && !player.getAbilities().instabuild;
        if (uses && fuel(stack) == 0) {
            user.stopUsingItem();
            return;
        }
        if (!(level instanceof ServerLevel server) || user.isUnderWater()) return;
        Flames.spray(server, user, 7, user instanceof Player ? 3 : 1.5f);
        int held = HOLD - remaining;
        if (held % 8 == 0) level.playSound(null, user.blockPosition(), SoundEvents.BLAZE_SHOOT, user.getSoundSource(), 0.5f, 0.6f);
        if (uses && held % TICKS_PER_UNIT == TICKS_PER_UNIT - 1) setFuel(stack, fuel(stack) - 1);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("item.blackhole.incinerator.tip1")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        lines.accept(Component.translatable("item.blackhole.incinerator.tip2").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("item.blackhole.incinerator.fuel", fuel(stack)).withStyle(ChatFormatting.YELLOW));
    }
}
