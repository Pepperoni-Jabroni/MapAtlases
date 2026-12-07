package pepjebs.mapatlases.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;
import pepjebs.mapatlases.utils.MapItemSavedDataExt;

import java.util.function.Predicate;

@Mixin(MapItemSavedData.class)
public class MapItemSavedDataMixin implements MapItemSavedDataExt {

    @Unique
    private int mapAtlases$id = -1;

    @Override
    public int mapAtlases$getId() {
        return mapAtlases$id;
    }

    @Override
    public void mapAtlases$setId(int id) {
        mapAtlases$id = id;
    }

    /**
     * Vanilla only keeps a player's marker on a map while they carry that exact filled map.
     * Count the map as carried if it is in the player's active atlas too.
     */
    @Redirect(method = "tickCarriedBy", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;contains(Ljava/util/function/Predicate;)Z"))
    private boolean mapAtlases$carriedInAtlas(Inventory inventory, Predicate<ItemStack> predicate) {
        if (inventory.contains(predicate)) return true;
        if (mapAtlases$id < 0) return false;
        ItemStack atlas = MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(inventory.player);
        return !atlas.isEmpty() && MapAtlasesAccessUtils.getMapIdsFromItemStack(atlas).contains(mapAtlases$id);
    }
}
