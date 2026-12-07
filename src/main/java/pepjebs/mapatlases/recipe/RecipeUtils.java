package pepjebs.mapatlases.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

import java.util.List;

final class RecipeUtils {
    private RecipeUtils() {}

    static List<ItemStack> nonEmpty(CraftingInput input) {
        return input.items().stream().filter(s -> !s.isEmpty()).toList();
    }
}
