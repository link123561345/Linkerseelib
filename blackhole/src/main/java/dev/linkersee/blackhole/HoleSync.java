package dev.linkersee.blackhole;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** One hole as the server sees it; a lifetime of 0 removes it. */
public record HoleSync(int id, double x, double y, double z, float radius, int age, int lifetime)
        implements CustomPacketPayload {
    public static final Type<HoleSync> TYPE = new Type<>(Identifier.fromNamespaceAndPath("blackhole", "sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HoleSync> CODEC =
            CustomPacketPayload.codec(HoleSync::write, HoleSync::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(id);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(radius);
        buf.writeVarInt(age);
        buf.writeVarInt(lifetime);
    }

    private static HoleSync read(RegistryFriendlyByteBuf buf) {
        return new HoleSync(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readVarInt(), buf.readVarInt());
    }

    @Override
    public Type<HoleSync> type() {
        return TYPE;
    }
}
