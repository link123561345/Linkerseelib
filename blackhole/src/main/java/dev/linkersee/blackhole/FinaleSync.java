package dev.linkersee.blackhole;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Starts the closing shot above the given patch of ground. A distant viewer is too far to see that ground.
 */
public record FinaleSync(double x, double y, double z, boolean distant) implements CustomPacketPayload {
    public static final Type<FinaleSync> TYPE = new Type<>(Identifier.fromNamespaceAndPath("blackhole", "finale"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FinaleSync> CODEC =
            CustomPacketPayload.codec(FinaleSync::write, FinaleSync::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeBoolean(distant);
    }

    private static FinaleSync read(RegistryFriendlyByteBuf buf) {
        return new FinaleSync(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean());
    }

    @Override
    public Type<FinaleSync> type() {
        return TYPE;
    }
}
