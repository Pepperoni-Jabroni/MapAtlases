package pepjebs.mapatlases.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import pepjebs.mapatlases.screen.MapAtlasesAtlasOverviewScreenHandler;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.client.ui.MapAtlasesHUD;
import pepjebs.mapatlases.networking.ActiveMapPayload;
import pepjebs.mapatlases.networking.OpenAtlasPayload;
import pepjebs.mapatlases.screen.MapAtlasesAtlasOverviewScreen;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

public class MapAtlasesClient implements ClientModInitializer {

    private static float worldMapZoomLevel = 1.0f;
    public static KeyMapping displayMapGUIBinding;
    /** Id of the atlas map the player is currently in, or -1. Sent by the server. */
    public static int currentMapStateId = -1;

    @Override
    public void onInitializeClient() {
        // 26.4: menu screens live in a client registry, keyed by the menu type's id
        Registry.register(BuiltInClientRegistries.MENU_SCREEN, MapAtlasesMod.id("atlas_overview"),
                (MenuScreens.ScreenConstructor<MapAtlasesAtlasOverviewScreenHandler, MapAtlasesAtlasOverviewScreen>)
                        MapAtlasesAtlasOverviewScreen::new);

        ClientPlayNetworking.registerGlobalReceiver(ActiveMapPayload.TYPE,
                (payload, context) -> currentMapStateId = payload.mapId());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> currentMapStateId = -1);

        displayMapGUIBinding = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.map_atlases.open_minimap",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_M,
                KeyMapping.Category.register(MapAtlasesMod.id("minimap"))));
        ClientTickEvents.END_CLIENT_TICK.register(MapAtlasesClient::onClientTick);

        HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS, MapAtlasesMod.id("minimap"),
                new MapAtlasesHUD());
    }

    private static void onClientTick(Minecraft client) {
        while (displayMapGUIBinding.consumeClick()) {
            if (client.level == null || client.player == null) return;
            if (MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(client.player).isEmpty()) return;
            ClientPlayNetworking.send(OpenAtlasPayload.INSTANCE);
        }
    }

    /** Scale applied to map markers when maps are drawn in the GUI (see GuiGraphicsExtractorMixin). */
    public static float getWorldMapZoomLevel() {
        return worldMapZoomLevel;
    }

    public static void setWorldMapZoomLevel(float zoom) {
        worldMapZoomLevel = zoom;
    }
}
