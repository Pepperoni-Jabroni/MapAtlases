/*
 * Forked from AntiqueAtlas's MixinCartographyTableHandlerSlot
 * (https://github.com/AntiqueAtlasTeam/AntiqueAtlas), under the GPL-3 license.
 */
package pepjebs.mapatlases.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

@Mixin(targets = "net.minecraft.world.inventory.CartographyTableMenu$5")
public class CartographyTableResultSlotMixin {
    // The anonymous slot's reference to its menu. Shadowing it avoids depending on the
    // constructor's signature, which 26.4 changed (it gained a Slot.Section parameter).
    @Shadow @Final CartographyTableMenu this$0;

    @Inject(method = "onTake", at = @At("HEAD"))
    private void mapAtlasOnTake(Player player, ItemStack stack, CallbackInfo ci) {
        ItemStack atlas = this$0.slots.get(CartographyTableMenu.MAP_SLOT).getItem();
        Slot additional = this$0.slots.get(CartographyTableMenu.ADDITIONAL_SLOT);
        if (!atlas.is(MapAtlasesMod.MAP_ATLAS)) return;
        ItemStack bottom = additional.getItem();
        if (bottom.is(Items.MAP) || (MapAtlasesMod.CONFIG.acceptPaperForEmptyMaps && bottom.is(Items.PAPER))) {
            // Every map added was used up. onTake already removes one of each input.
            int amountToTake = MapAtlasesAccessUtils.getMapCountToAdd(atlas, bottom);
            if (amountToTake > 1) additional.remove(amountToTake - 1);
        }
    }
}
