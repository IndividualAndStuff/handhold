package handhold;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Flat list: leader id, follower id, leader id, follower id... */
public record SyncPayload(List<Integer> pairs) implements CustomPacketPayload {
    public static final Type<SyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("handhold", "sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), SyncPayload::pairs, SyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
