/*
 * Forked from AntiqueAtlas's MixinCartographyTableScreenHandler
 * (https://github.com/AntiqueAtlasTeam/AntiqueAtlas), under the GPL-3 license.
 */
package pepjebs.mapatlases.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.AtlasContents;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mixin(CartographyTableMenu.class)
public abstract class CartographyTableMenuMixin extends AbstractContainerMenu {

    @Shadow @Final private ContainerLevelAccess access;
    @Shadow @Final private ResultContainer resultContainer;

    protected CartographyTableMenuMixin(@Nullable MenuType<?> type, int containerId) {
        super(type, containerId);
    }

    @Inject(method = "setupResultSlot", at = @At("HEAD"), cancellable = true)
    private void mapAtlasUpdateResult(ItemStack atlas, ItemStack bottomItem, ItemStack oldResult, CallbackInfo ci) {
        if (atlas.is(MapAtlasesMod.MAP_ATLAS) && bottomItem.is(MapAtlasesMod.MAP_ATLAS)) {
            // Merge two atlases
            List<Integer> allMapIds = new ArrayList<>(MapAtlasesAccessUtils.getMapIdsFromItemStack(atlas));
            allMapIds.addAll(MapAtlasesAccessUtils.getMapIdsFromItemStack(bottomItem));
            int halfEmptyCount = (int) Math.ceil((MapAtlasesAccessUtils.getEmptyMapCountFromItemStack(atlas)
                    + MapAtlasesAccessUtils.getEmptyMapCountFromItemStack(bottomItem)) / 2.0);
            this.access.execute((level, pos) -> {
                ItemStack result = new ItemStack(MapAtlasesMod.MAP_ATLAS, 2);
                MapAtlasesAccessUtils.setContents(result,
                        new AtlasContents(filterForUniqueMaps(level, allMapIds), halfEmptyCount));
                this.resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
            });
        } else if (atlas.is(MapAtlasesMod.MAP_ATLAS) && (bottomItem.is(Items.MAP)
                || (MapAtlasesMod.CONFIG.acceptPaperForEmptyMaps && bottomItem.is(Items.PAPER)))) {
            // Add empty maps
            ItemStack result = atlas.copyWithCount(1);
            AtlasContents contents = MapAtlasesAccessUtils.getContentsOrEmpty(result);
            int amountToAdd = MapAtlasesAccessUtils.getMapCountToAdd(atlas, bottomItem);
            MapAtlasesAccessUtils.setContents(result, contents.withEmptyMaps(contents.emptyMaps() + amountToAdd));
            this.resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
        } else if (atlas.is(MapAtlasesMod.MAP_ATLAS) && bottomItem.is(Items.FILLED_MAP)) {
            // Add a filled map
            MapId mapId = bottomItem.get(DataComponents.MAP_ID);
            if (mapId == null) return;
            ItemStack result = atlas.copyWithCount(1);
            AtlasContents contents = MapAtlasesAccessUtils.getContentsOrEmpty(result);
            List<Integer> ids = new ArrayList<>(contents.mapIds());
            if (!ids.contains(mapId.id())) ids.add(mapId.id());
            this.access.execute((level, pos) -> {
                MapAtlasesAccessUtils.setContents(result, contents.withMapIds(filterForUniqueMaps(level, ids)));
                this.resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
            });
        } else if (atlas.is(Items.BOOK) && bottomItem.is(Items.FILLED_MAP)) {
            // Book + filled map -> new atlas
            MapId mapId = bottomItem.get(DataComponents.MAP_ID);
            if (mapId == null) return;
            ItemStack result = new ItemStack(MapAtlasesMod.MAP_ATLAS);
            int pity = MapAtlasesMod.CONFIG != null ? Math.max(0, MapAtlasesMod.CONFIG.pityActivationMapCount) : 0;
            MapAtlasesAccessUtils.setContents(result, new AtlasContents(List.of(mapId.id()), pity));
            this.resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
        } else {
            return;
        }
        this.broadcastChanges();
        ci.cancel();
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void mapAtlasTransferSlot(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        if (index >= 0 && index <= 2) return;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (!stack.is(MapAtlasesMod.MAP_ATLAS)) return;
            if (!this.moveItemStackTo(stack, 0, 2, false)) {
                cir.setReturnValue(ItemStack.EMPTY);
            }
        }
    }

    /** Drops duplicate map ids, and maps that cover the same area of the same dimension. */
    private static List<Integer> filterForUniqueMaps(Level level, List<Integer> ids) {
        Map<String, Integer> unique = new LinkedHashMap<>();
        for (int id : ids) {
            MapItemSavedData data = MapAtlasesAccessUtils.getMapData(level, id);
            if (data == null) continue;
            unique.putIfAbsent(data.centerX + ":" + data.centerZ + ":" + data.dimension.identifier(), id);
        }
        return new ArrayList<>(unique.values());
    }
}
