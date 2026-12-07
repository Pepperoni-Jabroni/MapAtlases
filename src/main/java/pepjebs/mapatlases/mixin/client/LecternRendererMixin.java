package pepjebs.mapatlases.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.LecternRenderer;
import net.minecraft.client.renderer.blockentity.state.LecternRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pepjebs.mapatlases.client.LecternAtlasTexture;

/** Draws an atlas on lecterns holding one, instead of the enchanting-table book. */
@Mixin(LecternRenderer.class)
public class LecternRendererMixin {
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/LecternBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At("TAIL"))
    private void mapAtlases$extractAtlas(LecternBlockEntity lectern, LecternRenderState state, float partialTick,
                                         Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress,
                                         CallbackInfo ci) {
        ((LecternAtlasTexture.Holder) state).mapAtlases$setAtlasTexture(LecternAtlasTexture.forLectern(lectern));
    }

    @Inject(method = SUBMIT, at = @At("HEAD"))
    private void mapAtlases$beginSubmit(LecternRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                                        CameraRenderState camera, CallbackInfo ci) {
        LecternAtlasTexture.CURRENT.set(((LecternAtlasTexture.Holder) state).mapAtlases$getAtlasTexture());
    }

    @Inject(method = SUBMIT, at = @At("RETURN"))
    private void mapAtlases$endSubmit(LecternRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                                      CameraRenderState camera, CallbackInfo ci) {
        LecternAtlasTexture.CURRENT.remove();
    }

    @Redirect(method = SUBMIT, at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/blockentity/EnchantTableRenderer;BOOK_TEXTURE:Lnet/minecraft/client/resources/model/sprite/SpriteId;"))
    private SpriteId mapAtlases$bookTexture() {
        SpriteId atlas = LecternAtlasTexture.CURRENT.get();
        return atlas != null ? atlas : net.minecraft.client.renderer.blockentity.EnchantTableRenderer.BOOK_TEXTURE;
    }
}
