package dev.linkersee.blackhole.lab;

import dev.linkersee.blackhole.BlackHoleMod;
import dev.linkersee.blackhole.LabSync;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Radiation from standing near holes, 0..100. Past 40 the eyes and ears start to lie, past 70 the body weakens,
 * at 100 it takes damage. The suit keeps it out, the pads of a decontamination chamber wash it off.
 */
public final class Contamination {
    private static final AttachmentType<Float> LEVEL =
            AttachmentRegistry.createPersistent(LabBlocks.id("contamination"), com.mojang.serialization.Codec.FLOAT);
    private static final int STEP = 10;

    private Contamination() {
    }

    static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(Contamination::tick);
    }

    public static float get(ServerPlayer player) {
        return player.getAttachedOrElse(LEVEL, 0f);
    }

    public static void set(ServerPlayer player, float value) {
        player.setAttached(LEVEL, Math.clamp(value, 0, 100));
    }

    private static void tick(ServerLevel level) {
        if (level.getGameTime() % STEP != 0) return;
        for (ServerPlayer player : level.players()) {
            float before = get(player);
            var alarm = TerminalBlockEntity.alarmAt(level, player.blockPosition());
            boolean suit = player.getItemBySlot(EquipmentSlot.CHEST).getItem() == LabGear.SUIT;
            float change = -0.15f;
            if (player.isCreative() || player.isSpectator()) {
                change = -100;
            } else if (level.getBlockState(player.blockPosition().below()).is(LabGear.DECON)
                    || level.getBlockState(player.blockPosition()).is(LabGear.DECON)) {
                change = -8;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        player.getX(), player.getY() + 2.1, player.getZ(), 6, 0.3, 0.05, 0.3, 0.02);
            } else if (suit || Horizon.full(player)) {
                change = -0.5f;
            } else {
                if (BlackHoleMod.holesNear(level, player.blockPosition(), 12) > 0) change = 2.2f;
                if (alarm != null && alarm.critical()) change = Math.max(change, 0.7f);
            }
            float now = Math.clamp(before + change, 0, 100);
            if (now != before) set(player, now);
            if (now >= 70) {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, false, true));
            }
            if (now >= 100 && level.getGameTime() % 40 == 0) {
                player.hurtServer(level, level.damageSources().magic(), 2);
            }
            boolean sounding = alarm != null;
            // Silence is sent once, when it all ends.
            if ((now > 0 || sounding || before > 0) && ServerPlayNetworking.canSend(player, LabSync.Exposure.TYPE)) {
                ServerPlayNetworking.send(player, new LabSync.Exposure(now, sounding));
            }
        }
    }
}
