package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.Velocity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The reward, awake at last: it throws a singularity again and again, and held close while crouching it pushes
 * away everything around its owner.
 */
final class ArtifactItem extends Item {
    private static final double PULSE = 6;

    ArtifactItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server) {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isCrouching()) {
                pulse(server, player);
                player.getCooldowns().addCooldown(stack, 100);
            } else {
                Singularities.launch(server, player, 0.8f, 140);
                player.getCooldowns().addCooldown(stack, 600);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void pulse(ServerLevel level, Player player) {
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(PULSE),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.distanceTo(player) <= PULSE)) {
            Vec3 away = other.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            other.setDeltaMovement(away.scale(1.4).add(0, 0.45, 0));
            Velocity.changed(other);
        }
        for (int i = 0; i < 48; i++) {
            double angle = Math.PI * 2 * i / 48;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX() + Math.cos(angle) * 2, player.getY() + 0.8,
                    player.getZ() + Math.sin(angle) * 2, 4, 0.1, 0.2, 0.1, 0.4);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6f, 1.5f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("item.blackhole.hole_artifact.tip1")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        lines.accept(Component.translatable("item.blackhole.hole_artifact.tip2").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("item.blackhole.hole_artifact.tip3").withStyle(ChatFormatting.GRAY));
    }
}
