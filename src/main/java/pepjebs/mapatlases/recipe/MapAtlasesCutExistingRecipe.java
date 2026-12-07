package pepjebs.mapatlases.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.AtlasContents;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.ArrayList;
import java.util.List;

/** Atlas + shears -> the atlas's last filled map (or an empty map); the atlas stays in the grid. */
public class MapAtlasesCutExistingRecipe extends CustomRecipe {

    public static final MapAtlasesCutExistingRecipe INSTANCE = new MapAtlasesCutExistingRecipe();
    public static final RecipeSerializer<MapAtlasesCutExistingRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        List<ItemStack> stacks = RecipeUtils.nonEmpty(input);
        if (stacks.size() != 2) return false;
        ItemStack atlas = stacks.stream().filter(s -> s.is(MapAtlasesMod.MAP_ATLAS)).findFirst().orElse(ItemStack.EMPTY);
        ItemStack shears = stacks.stream().filter(s -> s.is(Items.SHEARS)).findFirst().orElse(ItemStack.EMPTY);
        if (atlas.isEmpty() || shears.isEmpty() || shears.getDamageValue() >= shears.getMaxDamage() - 1) return false;
        return MapAtlasesAccessUtils.hasAnyMap(atlas) || MapAtlasesAccessUtils.getEmptyMapCountFromItemStack(atlas) > 0;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack atlas = RecipeUtils.nonEmpty(input).stream()
                .filter(s -> s.is(MapAtlasesMod.MAP_ATLAS)).findFirst().orElse(ItemStack.EMPTY);
        List<Integer> mapIds = MapAtlasesAccessUtils.getMapIdsFromItemStack(atlas);
        if (!mapIds.isEmpty()) {
            return MapAtlasesAccessUtils.createMapItemStackFromId(mapIds.getLast());
        }
        if (MapAtlasesAccessUtils.getEmptyMapCountFromItemStack(atlas) > 0) {
            return new ItemStack(Items.MAP);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> list = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack cur = input.getItem(i);
            if (cur.is(Items.SHEARS)) {
                ItemStack shears = cur.copy();
                shears.setDamageValue(shears.getDamageValue() + 1);
                list.set(i, shears);
            } else if (cur.is(MapAtlasesMod.MAP_ATLAS)) {
                ItemStack atlas = cur.copyWithCount(1);
                AtlasContents contents = MapAtlasesAccessUtils.getContentsOrEmpty(atlas);
                if (!contents.mapIds().isEmpty()) {
                    List<Integer> ids = new ArrayList<>(contents.mapIds());
                    ids.removeLast();
                    contents = contents.withMapIds(ids);
                } else {
                    int multiplier = MapAtlasesMod.CONFIG != null ? MapAtlasesMod.CONFIG.mapEntryValueMultiplier : 1;
                    contents = contents.withEmptyMaps(contents.emptyMaps() - multiplier);
                }
                MapAtlasesAccessUtils.setContents(atlas, contents);
                list.set(i, atlas);
            }
        }
        return list;
    }

    @Override
    public RecipeSerializer<MapAtlasesCutExistingRecipe> getSerializer() {
        return SERIALIZER;
    }
}
