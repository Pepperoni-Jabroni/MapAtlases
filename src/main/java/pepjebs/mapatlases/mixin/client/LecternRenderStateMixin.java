package pepjebs.mapatlases.mixin.client;

import net.minecraft.client.renderer.blockentity.state.LecternRenderState;
import net.minecraft.client.resources.model.sprite.SpriteId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import pepjebs.mapatlases.client.LecternAtlasTexture;

@Mixin(LecternRenderState.class)
public class LecternRenderStateMixin implements LecternAtlasTexture.Holder {
    @Unique
    private SpriteId mapAtlases$atlasTexture;

    @Override
    public SpriteId mapAtlases$getAtlasTexture() {
        return mapAtlases$atlasTexture;
    }

    @Override
    public void mapAtlases$setAtlasTexture(SpriteId texture) {
        mapAtlases$atlasTexture = texture;
    }
}
