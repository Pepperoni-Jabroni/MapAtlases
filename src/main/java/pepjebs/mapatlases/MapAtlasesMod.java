package pepjebs.mapatlases;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.item.AtlasContents;
import pepjebs.mapatlases.item.DummyFilledMap;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerLifecycleEvents;
import pepjebs.mapatlases.networking.ActiveMapPayload;
import pepjebs.mapatlases.networking.OpenAtlasPayload;
import pepjebs.mapatlases.recipe.MapAtlasCreateRecipe;
import pepjebs.mapatlases.recipe.MapAtlasesAddRecipe;
import pepjebs.mapatlases.recipe.MapAtlasesCutExistingRecipe;
import pepjebs.mapatlases.screen.AtlasOverviewData;
import pepjebs.mapatlases.screen.MapAtlasesAtlasOverviewScreenHandler;

public class MapAtlasesMod implements ModInitializer {

    public static final String MOD_ID = "map_atlases";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);
    public static final String TRINKETS_MOD_ID = "trinkets";

    public static MapAtlasesConfig CONFIG = null;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static final DataComponentType<AtlasContents> ATLAS_CONTENTS = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE, id("atlas_contents"),
            DataComponentType.<AtlasContents>builder()
                    .persistent(AtlasContents.CODEC)
                    .networkSynchronized(AtlasContents.STREAM_CODEC)
                    .build());

    public static final ResourceKey<Item> ATLAS_KEY = ResourceKey.create(Registries.ITEM, id("atlas"));
    public static final ResourceKey<Item> DUMMY_FILLED_MAP_KEY = ResourceKey.create(Registries.ITEM, id("dummy_filled_map"));
    public static final MapAtlasItem MAP_ATLAS = Registry.register(BuiltInRegistries.ITEM, ATLAS_KEY,
            new MapAtlasItem(new Item.Properties().setId(ATLAS_KEY).stacksTo(16)));
    public static final Item DUMMY_FILLED_MAP = Registry.register(BuiltInRegistries.ITEM, DUMMY_FILLED_MAP_KEY,
            new DummyFilledMap(new Item.Properties().setId(DUMMY_FILLED_MAP_KEY)));

    public static final TagKey<Item> STICKY_ITEMS = TagKey.create(Registries.ITEM, id("sticky_crafting_items"));

    public static final SoundEvent ATLAS_OPEN_SOUND_EVENT = registerSound("atlas_open");
    public static final SoundEvent ATLAS_PAGE_TURN_SOUND_EVENT = registerSound("atlas_page_turn");
    public static final SoundEvent ATLAS_CREATE_MAP_SOUND_EVENT = registerSound("atlas_create_map");

    public static final ExtendedMenuType<MapAtlasesAtlasOverviewScreenHandler, AtlasOverviewData> ATLAS_OVERVIEW_HANDLER =
            Registry.register(BuiltInRegistries.MENU, id("atlas_overview"),
                    new ExtendedMenuType<>(MapAtlasesAtlasOverviewScreenHandler::new, AtlasOverviewData.STREAM_CODEC));

    private static SoundEvent registerSound(String name) {
        Identifier soundId = id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, soundId, SoundEvent.createVariableRangeEvent(soundId));
    }

    public static float soundScalar() {
        return CONFIG != null ? CONFIG.soundScalar : 1.0f;
    }

    @Override
    public void onInitialize() {
        AutoConfig.register(MapAtlasesConfig.class, JanksonConfigSerializer::new);
        CONFIG = AutoConfig.getConfigHolder(MapAtlasesConfig.class).getConfig();

        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("crafting_atlas"), MapAtlasCreateRecipe.SERIALIZER);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("adding_atlas"), MapAtlasesAddRecipe.SERIALIZER);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("cutting_atlas"), MapAtlasesCutExistingRecipe.SERIALIZER);

        PayloadTypeRegistry.serverboundPlay().register(OpenAtlasPayload.TYPE, OpenAtlasPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ActiveMapPayload.TYPE, ActiveMapPayload.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenAtlasPayload.TYPE, MapAtlasesServerLifecycleEvents::openGuiEvent);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                MapAtlasesServerLifecycleEvents.mapAtlasPlayerJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                MapAtlasesServerLifecycleEvents.forgetPlayer(handler.player));
        ServerTickEvents.START_SERVER_TICK.register(MapAtlasesServerLifecycleEvents::mapAtlasServerTick);
    }
}
