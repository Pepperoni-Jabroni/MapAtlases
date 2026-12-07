package pepjebs.mapatlases.networking;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pepjebs.mapatlases.MapAtlasesMod;

/** Client asks the server to open the atlas it is carrying (the "open minimap" key). */
public record OpenAtlasPayload() implements CustomPacketPayload {
    public static final OpenAtlasPayload INSTANCE = new OpenAtlasPayload();
    public static final Type<OpenAtlasPayload> TYPE = new Type<>(MapAtlasesMod.id("open_gui"));
    public static final StreamCodec<ByteBuf, OpenAtlasPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
