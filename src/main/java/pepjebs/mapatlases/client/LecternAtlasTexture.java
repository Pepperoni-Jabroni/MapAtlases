package pepjebs.mapatlases.client;

import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.utils.LecternAtlasState;

public final class LecternAtlasTexture {
    private LecternAtlasTexture() {}

    public static final SpriteId OVERWORLD = Sheets.BLOCK_ENTITIES_MAPPER.apply(MapAtlasesMod.id("lectern_atlas"));
    public static final SpriteId NETHER = Sheets.BLOCK_ENTITIES_MAPPER.apply(MapAtlasesMod.id("lectern_atlas_nether"));
    public static final SpriteId END = Sheets.BLOCK_ENTITIES_MAPPER.apply(MapAtlasesMod.id("lectern_atlas_end"));
    public static final SpriteId OTHER = Sheets.BLOCK_ENTITIES_MAPPER.apply(MapAtlasesMod.id("lectern_atlas_unknown"));

    /** Atlas texture for the lectern currently being submitted, or null for a normal book. */
    public static final ThreadLocal<SpriteId> CURRENT = new ThreadLocal<>();

    @Nullable
    public static SpriteId forLectern(LecternBlockEntity lectern) {
        BlockState state = lectern.getBlockState();
        if (!state.getValue(LecternBlock.HAS_BOOK)
                || !state.hasProperty(LecternAtlasState.HAS_ATLAS) || !state.getValue(LecternAtlasState.HAS_ATLAS)) {
            return null;
        }
        Level level = lectern.getLevel();
        if (level == null) return OTHER;
        if (level.dimension() == Level.OVERWORLD) return OVERWORLD;
        if (level.dimension() == Level.NETHER) return NETHER;
        if (level.dimension() == Level.END) return END;
        return OTHER;
    }

    public interface Holder {
        SpriteId mapAtlases$getAtlasTexture();

        void mapAtlases$setAtlasTexture(SpriteId texture);
    }
}
