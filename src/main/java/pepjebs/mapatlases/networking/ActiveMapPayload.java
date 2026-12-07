package pepjebs.mapatlases.networking;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pepjebs.mapatlases.MapAtlasesMod;

/** Server tells the client which of its atlas's maps is the active one (-1 for none). */
public record ActiveMapPayload(int mapId) implements CustomPacketPayload {
    public static final Type<ActiveMapPayload> TYPE = new Type<>(MapAtlasesMod.id("active_state_change"));
    public static final StreamCodec<ByteBuf, ActiveMapPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(ActiveMapPayload::new, ActiveMapPayload::mapId);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
