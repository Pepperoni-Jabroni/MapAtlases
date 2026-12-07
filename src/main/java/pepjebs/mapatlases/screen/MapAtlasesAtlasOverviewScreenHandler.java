package pepjebs.mapatlases.screen;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import pepjebs.mapatlases.MapAtlasesMod;

import java.util.LinkedHashMap;
import java.util.Map;

public class MapAtlasesAtlasOverviewScreenHandler extends AbstractContainerMenu {

    public final ItemStack atlas;
    public final int centerMapId;
    public final int atlasScale;
    /** Map id -> where it is. */
    public final Map<Integer, AtlasOverviewData.MapEntry> idsToCenters = new LinkedHashMap<>();

    public MapAtlasesAtlasOverviewScreenHandler(int syncId, Inventory inventory, AtlasOverviewData data) {
        super(MapAtlasesMod.ATLAS_OVERVIEW_HANDLER, syncId);
        this.atlas = data.atlas();
        this.centerMapId = data.centerMapId();
        this.atlasScale = data.atlasScale();
        for (AtlasOverviewData.MapEntry entry : data.maps()) {
            idsToCenters.put(entry.id(), entry);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
