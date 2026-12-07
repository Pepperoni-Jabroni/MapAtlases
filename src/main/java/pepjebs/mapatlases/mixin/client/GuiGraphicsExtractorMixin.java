package pepjebs.mapatlases.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import pepjebs.mapatlases.client.MapAtlasesClient;

/** Scales map markers drawn in the GUI, so they stay readable when many maps are shown small. */
@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsExtractorMixin {
    @Redirect(method = "map", at = @At(value = "INVOKE",
            target = "Lorg/joml/Matrix3x2fStack;scale(FF)Lorg/joml/Matrix3x2f;", ordinal = 0))
    private Matrix3x2f mapAtlases$scaleMarker(Matrix3x2fStack pose, float x, float y) {
        float zoom = MapAtlasesClient.getWorldMapZoomLevel();
        return pose.scale(x * zoom, y * zoom);
    }
}
