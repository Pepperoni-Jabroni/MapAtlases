package pepjebs.mapatlases.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerLifecycleEvents;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.function.Consumer;

public class MapAtlasItem extends Item {

    public MapAtlasItem(Properties properties) {
        super(properties);
    }

    public static int getMaxMapCount() {
        if (MapAtlasesMod.CONFIG != null) {
            return MapAtlasesMod.CONFIG.maxMapCount;
        }
        return 128;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> builder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, builder, flag);
        AtlasContents contents = MapAtlasesAccessUtils.getContents(stack);
        int mapSize = contents != null ? contents.mapCount() : 0;
        int empties = contents != null ? contents.emptyMaps() : 0;
        if (getMaxMapCount() != -1 && mapSize + empties >= getMaxMapCount()) {
            builder.accept(Component.translatable("item.map_atlases.atlas.tooltip_full")
                    .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        }
        builder.accept(Component.translatable("item.map_atlases.atlas.tooltip_1", mapSize)
                .withStyle(ChatFormatting.GRAY));
        if (MapAtlasesMod.CONFIG == null
                || (MapAtlasesMod.CONFIG.requireEmptyMapsToExpand && MapAtlasesMod.CONFIG.enableEmptyMapEntryAndFill)) {
            // An inactive atlas shows how many empty maps it *would* get when activated
            if (contents == null && MapAtlasesMod.CONFIG != null) {
                empties = MapAtlasesMod.CONFIG.pityActivationMapCount;
            }
            builder.accept(Component.translatable("item.map_atlases.atlas.tooltip_2", empties)
                    .withStyle(ChatFormatting.GRAY));
        }
        if (contents == null || contents.mapIds().isEmpty()) return;
        // The client may not know about every map in the atlas, so use the first one it knows
        MapItemSavedData data = null;
        for (int id : contents.mapIds()) {
            data = context.mapData(new MapId(id));
            if (data != null) break;
        }
        if (data != null) {
            builder.accept(Component.translatable("item.map_atlases.atlas.tooltip_3", 1 << data.scale)
                    .withStyle(ChatFormatting.GRAY));
        } else {
            builder.accept(Component.translatable("item.map_atlases.atlas.tooltip_unknown_scale")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack atlas = player.getItemInHand(hand);
        if (!MapAtlasesAccessUtils.hasAnyMap(atlas)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            MapAtlasesServerLifecycleEvents.openAtlasScreen(serverPlayer, atlas, false);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() == null || !MapAtlasesAccessUtils.hasAnyMap(context.getItemInHand())) {
            return super.useOn(context);
        }
        Level level = context.getLevel();
        BlockState blockState = level.getBlockState(context.getClickedPos());
        if (blockState.is(BlockTags.BANNERS)) {
            // Mark the banner on the map you're standing in
            if (level instanceof ServerLevel serverLevel) {
                var active = MapAtlasesAccessUtils.getActiveAtlasMapStateServer(
                        MapAtlasesAccessUtils.getCurrentDimMapInfoFromAtlas(serverLevel, context.getItemInHand()),
                        context.getPlayer());
                if (active == null || !active.getValue().toggleBanner(level, context.getClickedPos())) {
                    return InteractionResult.FAIL;
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }
}
