package pepjebs.mapatlases.utils;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.compat.TrinketsCompat;
import pepjebs.mapatlases.item.AtlasContents;
import pepjebs.mapatlases.item.MapAtlasItem;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class MapAtlasesAccessUtils {

    // Pre-26.3 atlases kept these in their item NBT (now inside minecraft:custom_data)
    private static final String LEGACY_MAPS = "maps";
    private static final String LEGACY_EMPTY = "empty";

    // ================== Atlas contents ==================

    /** The atlas's contents, or null if the atlas is inactive. */
    @Nullable
    public static AtlasContents getContents(ItemStack atlas) {
        AtlasContents contents = atlas.get(MapAtlasesMod.ATLAS_CONTENTS);
        if (contents != null) return contents;
        CustomData data = atlas.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        CompoundTag tag = data.copyTag();
        if (!tag.contains(LEGACY_MAPS) && !tag.contains(LEGACY_EMPTY)) return null;
        int[] ids = tag.getIntArray(LEGACY_MAPS).orElse(new int[0]);
        return new AtlasContents(Arrays.stream(ids).boxed().toList(), tag.getIntOr(LEGACY_EMPTY, 0));
    }

    public static AtlasContents getContentsOrEmpty(ItemStack atlas) {
        AtlasContents contents = getContents(atlas);
        return contents != null ? contents : AtlasContents.EMPTY;
    }

    public static void setContents(ItemStack atlas, AtlasContents contents) {
        atlas.set(MapAtlasesMod.ATLAS_CONTENTS, contents);
        CustomData data = atlas.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.contains(LEGACY_MAPS) || tag.contains(LEGACY_EMPTY)) {
                tag.remove(LEGACY_MAPS);
                tag.remove(LEGACY_EMPTY);
                if (tag.isEmpty()) atlas.remove(DataComponents.CUSTOM_DATA);
                else atlas.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            }
        }
    }

    public static List<Integer> getMapIdsFromItemStack(ItemStack atlas) {
        return getContentsOrEmpty(atlas).mapIds();
    }

    public static int getEmptyMapCountFromItemStack(ItemStack atlas) {
        return getContentsOrEmpty(atlas).emptyMaps();
    }

    public static boolean hasAnyMap(ItemStack atlas) {
        return !getMapIdsFromItemStack(atlas).isEmpty();
    }

    public static int getMapCountFromItemStack(ItemStack atlas) {
        return getMapIdsFromItemStack(atlas).size();
    }

    public static int getMapCountToAdd(ItemStack atlas, ItemStack bottomItem) {
        int amountToAdd = bottomItem.getCount();
        int existingMapCount = getMapCountFromItemStack(atlas) + getEmptyMapCountFromItemStack(atlas);
        if (MapAtlasesMod.CONFIG != null) {
            amountToAdd *= MapAtlasesMod.CONFIG.mapEntryValueMultiplier;
        }
        if (MapAtlasItem.getMaxMapCount() != -1
                && existingMapCount + bottomItem.getCount() > MapAtlasItem.getMaxMapCount()) {
            amountToAdd = MapAtlasItem.getMaxMapCount() - existingMapCount;
        }
        return amountToAdd;
    }

    // ================== Map data ==================

    @Nullable
    public static MapItemSavedData getMapData(Level level, int id) {
        MapItemSavedData data = MapItem.getSavedData(new MapId(id), level);
        if (data != null) MapItemSavedDataExt.tag(data, id);
        return data;
    }

    @Nullable
    public static MapItemSavedData getFirstMapStateFromAtlas(Level level, ItemStack atlas) {
        for (int id : getMapIdsFromItemStack(atlas)) {
            MapItemSavedData data = getMapData(level, id);
            if (data != null) return data;
        }
        return null;
    }

    /** All of the atlas's maps that this side knows about, keyed by map id (in atlas order). */
    public static Map<Integer, MapItemSavedData> getAllMapInfoFromAtlas(Level level, ItemStack atlas) {
        Map<Integer, MapItemSavedData> result = new LinkedHashMap<>();
        for (int id : getMapIdsFromItemStack(atlas)) {
            MapItemSavedData data = getMapData(level, id);
            if (data != null) result.put(id, data);
        }
        return result;
    }

    /** Server only: client-side map data doesn't know its real dimension. */
    public static Map<Integer, MapItemSavedData> getCurrentDimMapInfoFromAtlas(Level level, ItemStack atlas) {
        return getAllMapInfoFromAtlas(level, atlas).entrySet().stream()
                .filter(e -> e.getValue().dimension.equals(level.dimension()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    public static double distanceBetweenMapStateAndPlayer(MapItemSavedData data, Player player) {
        return Math.hypot(Math.abs(data.centerX - player.getX()), Math.abs(data.centerZ - player.getZ()));
    }

    @Nullable
    public static Map.Entry<Integer, MapItemSavedData> getActiveAtlasMapStateServer(
            Map<Integer, MapItemSavedData> currentDimMapInfos, Player player) {
        Map.Entry<Integer, MapItemSavedData> minDistState = null;
        for (Map.Entry<Integer, MapItemSavedData> state : currentDimMapInfos.entrySet()) {
            if (minDistState == null || distanceBetweenMapStateAndPlayer(minDistState.getValue(), player)
                    > distanceBetweenMapStateAndPlayer(state.getValue(), player)) {
                minDistState = state;
            }
        }
        return minDistState;
    }

    public static int getAtlasBlockScale(Level level, ItemStack atlas) {
        MapItemSavedData data = getFirstMapStateFromAtlas(level, atlas);
        return (1 << (data != null ? data.scale : 0)) * 128;
    }

    public static String getMapStateDimKey(MapItemSavedData data) {
        return data.dimension.identifier().toString();
    }

    public static String getPlayerDimKey(Player player) {
        return player.level().dimension().identifier().toString();
    }

    // ================== Finding the atlas ==================

    public static ItemStack getAtlasFromInventory(Inventory inventory) {
        return inventory.getNonEquipmentItems().stream()
                .filter(i -> i.is(MapAtlasesMod.MAP_ATLAS))
                .findFirst().orElse(ItemStack.EMPTY);
    }

    /** The atlas that is "active" for this player, per the activationLocation config. */
    public static ItemStack getAtlasFromPlayerByConfig(Player player) {
        Inventory inventory = player.getInventory();
        String location = MapAtlasesMod.CONFIG != null ? MapAtlasesMod.CONFIG.activationLocation : "HOTBAR";
        ItemStack itemStack = ItemStack.EMPTY;
        if (location.equals("INVENTORY")) {
            itemStack = getAtlasFromInventory(inventory);
        } else if (location.equals("HANDS")) {
            if (inventory.getSelectedItem().is(MapAtlasesMod.MAP_ATLAS)) itemStack = inventory.getSelectedItem();
        } else {
            itemStack = inventory.getNonEquipmentItems().stream()
                    .limit(Inventory.getSelectionSize())
                    .filter(i -> i.is(MapAtlasesMod.MAP_ATLAS))
                    .findFirst().orElse(ItemStack.EMPTY);
        }
        if (itemStack.isEmpty() && player.getOffhandItem().is(MapAtlasesMod.MAP_ATLAS)) {
            itemStack = player.getOffhandItem();
        }
        if (itemStack.isEmpty() && FabricLoader.getInstance().isModLoaded(MapAtlasesMod.TRINKETS_MOD_ID)) {
            itemStack = TrinketsCompat.getEquippedAtlas(player);
        }
        return itemStack;
    }

    public static ItemStack createMapItemStackFromId(int id) {
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, new MapId(id));
        return map;
    }
}
