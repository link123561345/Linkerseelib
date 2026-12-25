package dev.linkersee.blackhole.lab;

import dev.linkersee.blackhole.LabSync;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/** The server's side of notes, tapes and code pads. */
final class LabStory {
    private static final int LINE_TICKS = 60;
    private static final int TAPE_LINES = 4;

    /** A tape being played to somebody: one line of it at a time. */
    private static final class Playing {
        final ServerPlayer player;
        final int tape;
        int age;

        Playing(ServerPlayer player, int tape) {
            this.player = player;
            this.tape = tape;
        }
    }

    private static final List<Playing> PLAYING = new ArrayList<>();

    private LabStory() {
    }

    static void register() {
        PayloadTypeRegistry.clientboundPlay().register(LabSync.Exposure.TYPE, LabSync.Exposure.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LabSync.Note.TYPE, LabSync.Note.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LabSync.AskCode.TYPE, LabSync.AskCode.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(LabSync.EnterCode.TYPE, LabSync.EnterCode.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(LabSync.EnterCode.TYPE, (answer, context) ->
                context.server().execute(() -> enter(context.player(), BlockPos.of(answer.pos()), answer.code())));
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLAYING.clear());
    }

    static void askCode(ServerPlayer player, BlockPos pos) {
        if (ServerPlayNetworking.canSend(player, LabSync.AskCode.TYPE)) {
            ServerPlayNetworking.send(player, new LabSync.AskCode(pos.asLong()));
        }
    }

    static void showNote(ServerPlayer player, int number, int code) {
        if (ServerPlayNetworking.canSend(player, LabSync.Note.TYPE)) {
            ServerPlayNetworking.send(player, new LabSync.Note(number, code));
        }
    }

    private static void enter(ServerPlayer player, BlockPos pos, int code) {
        var level = (ServerLevel) player.level();
        // The answer comes from a client: the door has to be in reach and still locked.
        if (player.blockPosition().distSqr(pos) > 64 || !level.getBlockState(pos).is(LabGear.BULKHEAD)
                || level.getBlockState(pos).getValue(BulkheadBlock.LOCK) != BulkheadBlock.Lock.CODE) return;
        if (level.getBlockEntity(pos) instanceof LabData data && data.code() == code) {
            BulkheadBlock.open(level, pos);
        } else {
            player.sendOverlayMessage(Component.translatable("blackhole.keypad.wrong"));
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1, 1);
        }
    }

    static void playTape(ServerPlayer player, BlockPos pos, int tape) {
        PLAYING.removeIf(p -> p.player == player);
        PLAYING.add(new Playing(player, tape));
        player.level().playSound(null, pos, LabGear.TAPE_SOUND, SoundSource.RECORDS, 1.2f, 0.9f + tape * 0.07f);
    }

    private static void tick() {
        PLAYING.removeIf(playing -> {
            if (playing.age % LINE_TICKS == 0) {
                int line = playing.age / LINE_TICKS + 1;
                if (line > TAPE_LINES || playing.player.hasDisconnected()) return true;
                playing.player.sendSystemMessage(Component.translatable("blackhole.tape." + playing.tape + "." + line));
            }
            playing.age++;
            return false;
        });
    }
}
