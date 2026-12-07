package pepjebs.mapatlases.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.AtlasContents;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.List;

/** Book + sticky item + filled map -> atlas holding that map. */
public class MapAtlasCreateRecipe extends CustomRecipe {

    public static final MapAtlasCreateRecipe INSTANCE = new MapAtlasCreateRecipe();
    public static final RecipeSerializer<MapAtlasCreateRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        List<ItemStack> stacks = RecipeUtils.nonEmpty(input);
        if (stacks.size() != 3) return false;
        ItemStack filledMap = stacks.stream().filter(s -> s.is(Items.FILLED_MAP)).findFirst().orElse(ItemStack.EMPTY);
        boolean hasBook = stacks.stream().anyMatch(s -> s.is(Items.BOOK));
        boolean hasSticky = stacks.stream().anyMatch(s -> s.is(MapAtlasesMod.STICKY_ITEMS));
        return hasBook && hasSticky && !filledMap.isEmpty() && MapItem.getSavedData(filledMap, level) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack filledMap = RecipeUtils.nonEmpty(input).stream()
                .filter(s -> s.is(Items.FILLED_MAP)).findFirst().orElse(ItemStack.EMPTY);
        MapId mapId = filledMap.get(DataComponents.MAP_ID);
        if (mapId == null) return ItemStack.EMPTY;
        ItemStack atlas = new ItemStack(MapAtlasesMod.MAP_ATLAS);
        MapAtlasesAccessUtils.setContents(atlas, new AtlasContents(List.of(mapId.id()), 0));
        return atlas;
    }

    @Override
    public RecipeSerializer<MapAtlasCreateRecipe> getSerializer() {
        return SERIALIZER;
    }
}
