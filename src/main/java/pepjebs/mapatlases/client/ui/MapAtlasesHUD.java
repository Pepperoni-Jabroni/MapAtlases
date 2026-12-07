package pepjebs.mapatlases.client.ui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

/** The mini-map of the active atlas map, drawn in a corner of the HUD. */
@Environment(EnvType.CLIENT)
public class MapAtlasesHUD implements HudElement {

    public static final Identifier MAP_BACKGROUND = MapAtlasesMod.id("textures/gui/hud/map_background.png");
    public static final Identifier MAP_FOREGROUND = MapAtlasesMod.id("textures/gui/hud/map_foreground.png");

    private final MapRenderState mapRenderState = new MapRenderState();
    private int currentMapId = -1;

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (shouldDraw(client)) {
            renderMapHUD(client, graphics);
        }
    }

    private boolean shouldDraw(Minecraft client) {
        if (client.player == null || client.level == null) return false;
        if (MapAtlasesMod.CONFIG != null && !MapAtlasesMod.CONFIG.drawMiniMapHUD) return false;
        if (client.getDebugOverlay().showDebugScreen()) return false;
        ItemStack atlas = MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(client.player);
        if (atlas.isEmpty()) return false;
        // The active map must belong to the atlas we're carrying
        return MapAtlasesClient.currentMapStateId >= 0
                && MapAtlasesAccessUtils.getMapIdsFromItemStack(atlas).contains(MapAtlasesClient.currentMapStateId);
    }

    private void renderMapHUD(Minecraft client, GuiGraphicsExtractor graphics) {
        MapAtlasesConfig config = MapAtlasesMod.CONFIG;
        int curMapId = MapAtlasesClient.currentMapStateId;
        MapId mapId = new MapId(curMapId);
        MapItemSavedData state = client.level.getMapData(mapId);
        if (state == null) return;
        // Page-turn sound when walking onto another map
        if (curMapId != currentMapId) {
            if (currentMapId != -1) {
                client.getSoundManager().play(SimpleSoundInstance.forUI(
                        MapAtlasesMod.ATLAS_PAGE_TURN_SOUND_EVENT, 1.0F, MapAtlasesMod.soundScalar()));
            }
            currentMapId = curMapId;
        }

        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int mapBgScaledSize = (int) Math.floor((config != null ? config.forceMiniMapScaling : 20) / 100.0 * screenHeight);
        double drawnMapBufferSize = mapBgScaledSize / 20.0;
        int mapDataScaledSize = (int) (mapBgScaledSize - (2 * drawnMapBufferSize));
        float mapDataScale = mapDataScaledSize / 128.0f;
        String anchorLocation = config != null ? config.miniMapAnchoring : "UpperLeft";
        int x = anchorLocation.contains("Left") ? 0 : screenWidth - mapBgScaledSize;
        int y = anchorLocation.contains("Lower") ? screenHeight - mapBgScaledSize : 0;
        if (config != null) {
            x += config.miniMapHorizontalOffset;
            y += config.miniMapVerticalOffset;
        }
        if (anchorLocation.contentEquals("UpperRight")) {
            // Stay below the status-effect icons
            boolean hasBeneficial = client.player.getActiveEffects().stream()
                    .anyMatch(p -> p.getEffect().value().isBeneficial());
            boolean hasNegative = client.player.getActiveEffects().stream()
                    .anyMatch(p -> !p.getEffect().value().isBeneficial());
            int offsetForEffects = config != null ? config.activePotionVerticalOffset : 26;
            if (hasNegative && y < 2 * offsetForEffects) {
                y += (2 * offsetForEffects - y);
            } else if (hasBeneficial && y < offsetForEffects) {
                y += (offsetForEffects - y);
            }
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_BACKGROUND, x, y, 0, 0,
                mapBgScaledSize, mapBgScaledSize, mapBgScaledSize, mapBgScaledSize);

        // Map data
        client.getMapRenderer().extractRenderState(mapId, state, mapRenderState);
        // GUI map drawing renders like an item frame and skips the player marker; show everything
        for (var decoration : mapRenderState.decorations) {
            decoration.renderOnFrame = true;
        }
        MapAtlasesClient.setWorldMapZoomLevel(config != null ? config.miniMapIconScale : 1.0f);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate((float) (x + drawnMapBufferSize), (float) (y + drawnMapBufferSize));
        pose.scale(mapDataScale, mapDataScale);
        graphics.map(mapRenderState);
        pose.popMatrix();
        MapAtlasesClient.setWorldMapZoomLevel(1.0f);

        graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_FOREGROUND, x, y, 0, 0,
                mapBgScaledSize, mapBgScaledSize, mapBgScaledSize, mapBgScaledSize);

        // Coords and biome under the map
        float textScaling = config != null ? config.minimapCoordsAndBiomeScale : 1.0f;
        int textHeightOffset = mapBgScaledSize + 4;
        if (anchorLocation.contains("Lower")) {
            textHeightOffset = (int) (-24 * textScaling);
        }
        if (config == null || config.drawMinimapCoords) {
            BlockPos pos = new BlockPos(towardsZero(client.player.getX()), towardsZero(client.player.getY()),
                    towardsZero(client.player.getZ()));
            drawScaledText(graphics, x, y, pos.toShortString(), textScaling, mapBgScaledSize, textHeightOffset);
            textHeightOffset += (int) (12 * textScaling);
        }
        if (config == null || config.drawMinimapBiome) {
            drawScaledText(graphics, x, y, getBiomeStringToDisplay(client.level, client.player.blockPosition()),
                    textScaling, mapBgScaledSize, textHeightOffset);
        }
    }

    private static int towardsZero(double d) {
        return d < 0.0 ? -Mth.floor(-d) : Mth.floor(d);
    }

    public static void drawScaledText(GuiGraphicsExtractor graphics, int x, int y, String text, float textScaling,
                                      int originOffsetWidth, int originOffsetHeight) {
        Minecraft client = Minecraft.getInstance();
        float textWidth = client.font.width(text) * textScaling;
        float textX = (float) (x + (originOffsetWidth / 2.0) - (textWidth / 2.0));
        float textY = y + originOffsetHeight;
        if (textX + textWidth >= graphics.guiWidth()) {
            textX = graphics.guiWidth() - textWidth;
        }
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(textX, textY);
        pose.scale(textScaling, textScaling);
        graphics.text(client.font, text, 1, 1, 0xFF595959, false);
        graphics.text(client.font, text, 0, 0, 0xFFE0E0E0, false);
        pose.popMatrix();
    }

    private static String getBiomeStringToDisplay(Level level, BlockPos blockPos) {
        return level.getBiome(blockPos).unwrapKey()
                .map(key -> net.minecraft.client.resources.language.I18n.get(
                        Util.makeDescriptionId("biome", key.identifier())))
                .orElse("");
    }
}
