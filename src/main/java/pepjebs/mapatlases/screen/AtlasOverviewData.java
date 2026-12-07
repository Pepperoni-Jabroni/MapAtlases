package pepjebs.mapatlases.screen;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Sent to the client when the atlas screen opens: where each map is, and which one to centre on. */
public record AtlasOverviewData(ItemStack atlas, int centerMapId, int atlasScale, List<MapEntry> maps) {

    public record MapEntry(int id, String dimension, int centerX, int centerZ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, MapEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MapEntry::id,
                ByteBufCodecs.STRING_UTF8, MapEntry::dimension,
                ByteBufCodecs.INT, MapEntry::centerX,
                ByteBufCodecs.INT, MapEntry::centerZ,
                MapEntry::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, AtlasOverviewData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, AtlasOverviewData::atlas,
            ByteBufCodecs.VAR_INT, AtlasOverviewData::centerMapId,
            ByteBufCodecs.VAR_INT, AtlasOverviewData::atlasScale,
            MapEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), AtlasOverviewData::maps,
            AtlasOverviewData::new);
}
