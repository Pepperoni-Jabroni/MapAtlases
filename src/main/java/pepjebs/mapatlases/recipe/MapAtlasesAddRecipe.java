package pepjebs.mapatlases.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.AtlasContents;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Atlas + filled maps / empty maps (/ paper) -> atlas holding them. */
public class MapAtlasesAddRecipe extends CustomRecipe {

    public static final MapAtlasesAddRecipe INSTANCE = new MapAtlasesAddRecipe();
    public static final RecipeSerializer<MapAtlasesAddRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        List<ItemStack> stacks = RecipeUtils.nonEmpty(input);
        // Exactly one atlas, plus at least one thing to add
        if (stacks.size() < 2 || stacks.stream().filter(s -> s.is(MapAtlasesMod.MAP_ATLAS)).count() != 1) return false;
        ItemStack atlas = stacks.stream().filter(s -> s.is(MapAtlasesMod.MAP_ATLAS)).findFirst().orElseThrow();

        List<Item> allowed = new ArrayList<>(List.of(Items.FILLED_MAP, MapAtlasesMod.MAP_ATLAS));
        if (MapAtlasesMod.CONFIG == null || MapAtlasesMod.CONFIG.enableEmptyMapEntryAndFill) allowed.add(Items.MAP);
        if (MapAtlasesMod.CONFIG != null && MapAtlasesMod.CONFIG.acceptPaperForEmptyMaps) allowed.add(Items.PAPER);
        if (!stacks.stream().allMatch(s -> allowed.contains(s.getItem()))) return false;

        // Don't go over the atlas's capacity
        int mapCount = MapAtlasesAccessUtils.getMapCountFromItemStack(atlas)
                + MapAtlasesAccessUtils.getEmptyMapCountFromItemStack(atlas);
        if (MapAtlasItem.getMaxMapCount() != -1 && mapCount + stacks.size() - 1 > MapAtlasItem.getMaxMapCount()) {
            return false;
        }

        // Filled maps must all be the same scale as the atlas's maps
        MapItemSavedData sample = MapAtlasesAccessUtils.getFirstMapStateFromAtlas(level, atlas);
        List<MapItemSavedData> newMaps = stacks.stream()
                .filter(s -> s.is(Items.FILLED_MAP))
                .map(s -> MapItem.getSavedData(s, level))
                .toList();
        if (newMaps.stream().anyMatch(Objects::isNull)) return false;
        if (sample == null && !newMaps.isEmpty()) sample = newMaps.getFirst();
        MapItemSavedData finalSample = sample;
        return newMaps.stream().allMatch(m -> m.scale == finalSample.scale);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        List<ItemStack> stacks = RecipeUtils.nonEmpty(input);
        ItemStack atlas = stacks.stream().filter(s -> s.is(MapAtlasesMod.MAP_ATLAS)).findFirst()
                .map(s -> s.copyWithCount(1)).orElse(ItemStack.EMPTY);
        if (atlas.isEmpty()) return ItemStack.EMPTY;
        int emptyMapCount = (int) stacks.stream().filter(s -> s.is(Items.MAP) || s.is(Items.PAPER)).count();
        if (MapAtlasesMod.CONFIG != null) {
            emptyMapCount *= MapAtlasesMod.CONFIG.mapEntryValueMultiplier;
        }
        AtlasContents contents = MapAtlasesAccessUtils.getContentsOrEmpty(atlas);
        List<Integer> ids = new ArrayList<>(contents.mapIds());
        for (ItemStack s : stacks) {
            MapId id = s.get(DataComponents.MAP_ID);
            if (s.is(Items.FILLED_MAP) && id != null) ids.add(id.id());
        }
        MapAtlasesAccessUtils.setContents(atlas,
                contents.withMapIds(ids).withEmptyMaps(contents.emptyMaps() + emptyMapCount));
        return atlas;
    }

    @Override
    public RecipeSerializer<MapAtlasesAddRecipe> getSerializer() {
        return SERIALIZER;
    }
}
