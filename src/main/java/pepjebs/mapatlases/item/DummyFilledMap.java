package pepjebs.mapatlases.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Only shown in the recipe book, standing in for "any filled map". */
public class DummyFilledMap extends Item {
    public DummyFilledMap(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> builder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, builder, flag);
        builder.accept(Component.translatable("item.map_atlases.dummy_filled_map.dummy")
                .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.map_atlases.dummy_filled_map.desc")
                .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
    }
}
