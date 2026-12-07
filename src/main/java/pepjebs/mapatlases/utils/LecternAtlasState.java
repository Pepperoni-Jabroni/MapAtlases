package pepjebs.mapatlases.utils;

import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Extra state added to the vanilla lectern, so it (and its renderer) know an atlas sits on it. */
public final class LecternAtlasState {
    private LecternAtlasState() {}

    public static final BooleanProperty HAS_ATLAS = BooleanProperty.create("has_atlas");
}
