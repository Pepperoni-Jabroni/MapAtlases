package pepjebs.mapatlases.screen;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Opens the atlas overview for a specific atlas stack (carried, or sitting on a lectern). */
public class AtlasMenuProvider implements ExtendedMenuProvider<AtlasOverviewData> {

    private final ItemStack atlas;

    public AtlasMenuProvider(ItemStack atlas) {
        this.atlas = atlas;
    }

    public static boolean canOpen(ItemStack atlas) {
        return atlas.is(MapAtlasesMod.MAP_ATLAS) && MapAtlasesAccessUtils.hasAnyMap(atlas);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(MapAtlasesMod.MAP_ATLAS.getDescriptionId());
    }

    @Override
    public AtlasOverviewData getScreenOpeningData(ServerPlayer player) {
        var level = player.level();
        Map<Integer, MapItemSavedData> mapInfos = MapAtlasesAccessUtils.getAllMapInfoFromAtlas(level, atlas);
        List<AtlasOverviewData.MapEntry> entries = new ArrayList<>();
        for (Map.Entry<Integer, MapItemSavedData> e : mapInfos.entrySet()) {
            MapItemSavedData data = e.getValue();
            entries.add(new AtlasOverviewData.MapEntry(e.getKey(),
                    MapAtlasesAccessUtils.getMapStateDimKey(data), data.centerX, data.centerZ));
        }
        var active = MapAtlasesAccessUtils.getActiveAtlasMapStateServer(
                MapAtlasesAccessUtils.getCurrentDimMapInfoFromAtlas(level, atlas), player);
        // An atlas with nothing in this dimension (e.g. on a lectern) just opens on its first map
        int centerMap = active != null ? active.getKey() : entries.isEmpty() ? -1 : entries.getFirst().id();
        return new AtlasOverviewData(atlas.copy(), centerMap,
                MapAtlasesAccessUtils.getAtlasBlockScale(level, atlas), entries);
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player player) {
        return new MapAtlasesAtlasOverviewScreenHandler(syncId, inventory, getScreenOpeningData((ServerPlayer) player));
    }
}
