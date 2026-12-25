package dev.linkersee.blackhole;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** The small messages of the laboratory. */
public final class LabSync {
    private LabSync() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("blackhole", name));
    }

    /** How irradiated the player is, 0..100, and whether an alarm is sounding around them. */
    public record Exposure(float level, boolean alarm) implements CustomPacketPayload {
        public static final Type<Exposure> TYPE = LabSync.type("exposure");
        public static final StreamCodec<RegistryFriendlyByteBuf, Exposure> CODEC = CustomPacketPayload.codec(
                (p, buf) -> {
                    buf.writeFloat(p.level);
                    buf.writeBoolean(p.alarm);
                }, buf -> new Exposure(buf.readFloat(), buf.readBoolean()));

        @Override
        public Type<Exposure> type() {
            return TYPE;
        }
    }

    /** Opens a note for reading. */
    public record Note(int number, int code) implements CustomPacketPayload {
        public static final Type<Note> TYPE = LabSync.type("note");
        public static final StreamCodec<RegistryFriendlyByteBuf, Note> CODEC = CustomPacketPayload.codec(
                (p, buf) -> {
                    buf.writeVarInt(p.number);
                    buf.writeVarInt(p.code);
                }, buf -> new Note(buf.readVarInt(), buf.readVarInt()));

        @Override
        public Type<Note> type() {
            return TYPE;
        }
    }

    /** Asks the player for the code of a locked door. */
    public record AskCode(long pos) implements CustomPacketPayload {
        public static final Type<AskCode> TYPE = LabSync.type("ask_code");
        public static final StreamCodec<RegistryFriendlyByteBuf, AskCode> CODEC = CustomPacketPayload.codec(
                (p, buf) -> buf.writeLong(p.pos), buf -> new AskCode(buf.readLong()));

        @Override
        public Type<AskCode> type() {
            return TYPE;
        }
    }

    /** The player's answer. */
    public record EnterCode(long pos, int code) implements CustomPacketPayload {
        public static final Type<EnterCode> TYPE = LabSync.type("enter_code");
        public static final StreamCodec<RegistryFriendlyByteBuf, EnterCode> CODEC = CustomPacketPayload.codec(
                (p, buf) -> {
                    buf.writeLong(p.pos);
                    buf.writeVarInt(p.code);
                }, buf -> new EnterCode(buf.readLong(), buf.readVarInt()));

        @Override
        public Type<EnterCode> type() {
            return TYPE;
        }
    }
}
