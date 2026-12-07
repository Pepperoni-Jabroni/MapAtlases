package pepjebs.mapatlases.utils;

import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Lets a map's saved data remember its own id, which vanilla doesn't store on it. */
public interface MapItemSavedDataExt {
    int mapAtlases$getId();

    void mapAtlases$setId(int id);

    static void tag(MapItemSavedData data, int id) {
        ((MapItemSavedDataExt) data).mapAtlases$setId(id);
    }
}
