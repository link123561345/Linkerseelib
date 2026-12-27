package dev.linkersee.blackhole.lab;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A shard of a horizon in an iron cage: thrown, it opens a small hole for a few seconds. */
final class GrenadeItem extends TipItem {
    GrenadeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            Singularities.launch(server, player, 0.6f, 100, false);
            player.getCooldowns().addCooldown(stack, 40);
            if (!player.isCreative()) stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
