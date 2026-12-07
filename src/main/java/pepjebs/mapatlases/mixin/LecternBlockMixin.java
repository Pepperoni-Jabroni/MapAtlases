package pepjebs.mapatlases.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.util.Prediction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.utils.LecternAtlasState;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerLifecycleEvents;

@Mixin(LecternBlock.class)
public abstract class LecternBlockMixin extends Block {

    public LecternBlockMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void mapAtlases$defaultState(Properties properties, CallbackInfo ci) {
        this.registerDefaultState(this.defaultBlockState().setValue(LecternAtlasState.HAS_ATLAS, false));
    }

    @Inject(method = "createBlockStateDefinition", at = @At("RETURN"))
    private void mapAtlases$addAtlasProperty(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
        builder.add(LecternAtlasState.HAS_ATLAS);
    }

    /** Placing an atlas (it's in #lectern_books, so vanilla does the placing) marks the lectern. */
    @Inject(method = "placeBook", at = @At("TAIL"))
    private static void mapAtlases$markAtlas(LivingEntity sourceEntity, Level level, BlockPos pos, BlockState state,
                                             ItemStack book, CallbackInfo ci) {
        if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern && lectern.getBook().is(MapAtlasesMod.MAP_ATLAS)) {
            BlockState current = level.getBlockState(pos);
            if (current.hasProperty(LecternAtlasState.HAS_ATLAS)) {
                level.setBlockAndUpdate(pos, current.setValue(LecternAtlasState.HAS_ATLAS, true));
            }
        }
    }

    /** Whenever the book is taken off, the lectern no longer holds an atlas. */
    @ModifyVariable(method = "resetBookState", at = @At("HEAD"), argsOnly = true)
    private static BlockState mapAtlases$clearAtlas(BlockState state, Entity sourceEntity, Level level, BlockPos pos,
                                                    BlockState original, boolean hasBook) {
        if (!hasBook && state.hasProperty(LecternAtlasState.HAS_ATLAS)) {
            return state.setValue(LecternAtlasState.HAS_ATLAS, false);
        }
        return state;
    }

    /** Using a lectern holding an atlas opens the atlas instead of the book screen. */
    @Inject(method = "openScreen", at = @At("HEAD"), cancellable = true)
    private void mapAtlases$openAtlas(Level level, BlockPos pos, Player player, CallbackInfo ci) {
        if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern
                && lectern.getBook().is(MapAtlasesMod.MAP_ATLAS)
                && player instanceof ServerPlayer serverPlayer) {
            MapAtlasesServerLifecycleEvents.openAtlasScreen(serverPlayer, lectern.getBook(), true);
            ci.cancel();
        }
    }

    /** Sneak-using the lectern takes the atlas back. */
    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void mapAtlases$takeAtlas(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                                      CallbackInfoReturnable<InteractionResult> cir) {
        if (!player.isSecondaryUseActive()
                || !state.hasProperty(LecternAtlasState.HAS_ATLAS) || !state.getValue(LecternAtlasState.HAS_ATLAS)) return;
        if (!(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern)) return;
        if (!level.isClientSide()) {
            ItemStack atlas = lectern.getBook().copy();
            lectern.setBook(ItemStack.EMPTY);
            LecternBlock.resetBookState(player, level, pos, state, false);
            player.getInventory().placeItemBackInInventory(atlas, Prediction.SERVER_ONLY);
        }
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
