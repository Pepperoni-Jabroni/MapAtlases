package pepjebs.mapatlases.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * What an atlas holds: the ids of its filled maps and a count of stored empty maps.
 * An atlas without this component is "inactive" (it has never been used).
 */
public record AtlasContents(List<Integer> mapIds, int emptyMaps) {

    public static final AtlasContents EMPTY = new AtlasContents(List.of(), 0);

    public static final Codec<AtlasContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.listOf().optionalFieldOf("maps", List.of()).forGetter(AtlasContents::mapIds),
            Codec.INT.optionalFieldOf("empty", 0).forGetter(AtlasContents::emptyMaps)
    ).apply(i, AtlasContents::new));

    public static final StreamCodec<ByteBuf, AtlasContents> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), AtlasContents::mapIds,
            ByteBufCodecs.VAR_INT, AtlasContents::emptyMaps,
            AtlasContents::new);

    public AtlasContents {
        mapIds = List.copyOf(mapIds);
    }

    public int mapCount() {
        return mapIds.size();
    }

    public boolean contains(int mapId) {
        return mapIds.contains(mapId);
    }

    public AtlasContents withEmptyMaps(int count) {
        return new AtlasContents(mapIds, Math.max(0, count));
    }

    public AtlasContents withMapIds(List<Integer> ids) {
        return new AtlasContents(new ArrayList<>(new LinkedHashSet<>(ids)), emptyMaps);
    }

    public AtlasContents withMapAdded(int id) {
        if (mapIds.contains(id)) return this;
        List<Integer> ids = new ArrayList<>(mapIds);
        ids.add(id);
        return new AtlasContents(ids, emptyMaps);
    }
}
