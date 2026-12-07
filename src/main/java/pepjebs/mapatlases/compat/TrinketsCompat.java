package pepjebs.mapatlases.compat;

import eu.pb4.trinkets.api.TrinketSlotAccess;
import eu.pb4.trinkets.api.TrinketsApi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import pepjebs.mapatlases.MapAtlasesMod;

/** Only loaded when Trinkets (Updated) is installed. */
public final class TrinketsCompat {
    private TrinketsCompat() {}

    public static ItemStack getEquippedAtlas(Player player) {
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment == null) return ItemStack.EMPTY;
        return attachment.findFirst(MapAtlasesMod.MAP_ATLAS).map(TrinketSlotAccess::get).orElse(ItemStack.EMPTY);
    }
}
