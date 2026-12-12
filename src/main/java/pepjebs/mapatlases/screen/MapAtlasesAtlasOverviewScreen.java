package pepjebs.mapatlases.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.core.Holder;
import org.joml.Vector2i;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.client.ui.MapAtlasesHUD;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// TODO: If the atlas world map scaling changes, MAX_TAB_DISP needs to change too
// TODO: Map Icon Selectors don't look right at non-default scaling
public class MapAtlasesAtlasOverviewScreen extends AbstractContainerScreen<MapAtlasesAtlasOverviewScreenHandler> {

    public static final Identifier ATLAS_FOREGROUND = MapAtlasesMod.id("textures/gui/screen/atlas_foreground.png");
    public static final Identifier ATLAS_BACKGROUND = MapAtlasesMod.id("textures/gui/screen/atlas_background.png");
    public static final Identifier PAGE_SELECTED = MapAtlasesMod.id("textures/gui/screen/page_selected.png");
    public static final Identifier PAGE_UNSELECTED = MapAtlasesMod.id("textures/gui/screen/page_unselected.png");
    public static final Identifier PAGE_OVERWORLD = MapAtlasesMod.id("textures/gui/screen/overworld_atlas_page.png");
    public static final Identifier PAGE_NETHER = MapAtlasesMod.id("textures/gui/screen/nether_atlas_page.png");
    public static final Identifier PAGE_END = MapAtlasesMod.id("textures/gui/screen/end_atlas_page.png");
    public static final Identifier PAGE_OTHER = MapAtlasesMod.id("textures/gui/screen/unknown_atlas_page.png");
    private static final int ZOOM_BUCKET = 4;
    private static final int PAN_BUCKET = 25;
    private static final int MAX_TAB_DISP = 7;

    private final ItemStack atlas;
    private final int centerMapId;
    private final Map<Integer, AtlasOverviewData.MapEntry> idsToCenters;
    private final int atlasScale;
    private final String initialWorldSelected;
    private String currentWorldSelected;
    private int currentXCenter;
    private int currentZCenter;
    private double mouseXOffset = 0;
    private double mouseYOffset = 0;
    private boolean panning = false;
    private double lastPanX = 0;
    private double lastPanY = 0;
    private double rawMouseXMoved = 0;
    private double rawMouseYMoved = 0;
    private int zoomValue = ZOOM_BUCKET;
    private int mapIconSelectorOffset = 0;
    private int dimSelectorOffset = 0;

    private record MapInfo(int id, String dimension, int centerX, int centerZ, MapItemSavedData state) {}

    /** A point of interest (banner, structure marker, ...) on one of the atlas's maps. */
    private record MapIcon(int mapId, MapDecoration decoration) {}

    public MapAtlasesAtlasOverviewScreen(MapAtlasesAtlasOverviewScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        atlas = handler.atlas;
        idsToCenters = handler.idsToCenters;
        centerMapId = handler.centerMapId;
        atlasScale = handler.atlasScale;
        initialWorldSelected = MapAtlasesAccessUtils.getPlayerDimKey(inventory.player);
        AtlasOverviewData.MapEntry center = idsToCenters.get(centerMapId);
        if (center != null) {
            currentXCenter = center.centerX();
            currentZCenter = center.centerZ();
            currentWorldSelected = center.dimension();
        } else {
            currentWorldSelected = initialWorldSelected;
        }
        net.minecraft.client.Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(MapAtlasesMod.ATLAS_OPEN_SOUND_EVENT), 1.0F, MapAtlasesMod.soundScalar()));
    }

    private static MapAtlasesConfig config() {
        return MapAtlasesMod.CONFIG;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (minecraft == null || minecraft.player == null || minecraft.level == null) return;
        int atlasBgScaledSize = getAtlasBgScaledSize();
        double drawnMapBufferSize = atlasBgScaledSize / 18.0;
        int atlasDataScaledSize = (int) (atlasBgScaledSize - (2 * drawnMapBufferSize));
        int zoomLevelDim = getZoomLevelDim();
        float mapTextureScale = (float) (atlasDataScaledSize / (128.0 * zoomLevelDim));
        Vector2i centerTile = blockPosToMapTile(currentXCenter, currentZCenter, atlasScale);
        int regionX = centerTile.x - (zoomLevelDim / 2);
        int regionY = centerTile.y - (zoomLevelDim / 2);

        double y = (height / 2.0) - (atlasBgScaledSize / 2.0);
        double x = (width / 2.0) - (atlasBgScaledSize / 2.0);
        graphics.blit(GuiPipeline.TEXTURED, ATLAS_BACKGROUND, (int) x, (int) y, 0, 0,
                atlasBgScaledSize, atlasBgScaledSize, atlasBgScaledSize, atlasBgScaledSize);

        drawDimensionSelectors(graphics, x, y, atlasBgScaledSize);
        drawMapIconSelectors(graphics, x, y, atlasBgScaledSize);

        // Draw the maps: those without points of interest first, so their edges don't cover the icons
        MapInfo[][] mapGrid = createMapGrid(currentWorldSelected, regionX, regionY, zoomLevelDim);
        double mapTextX = x + drawnMapBufferSize;
        double mapTextY = y + drawnMapBufferSize;
        Optional<Integer> playerIconMapId = getPlayerIconMapId(mapGrid);
        MapAtlasesClient.setWorldMapZoomLevel(zoomLevelDim * (config() != null ? config().worldMapIconScale : 1.0f));
        for (int pass = 0; pass < 2; pass++) {
            for (int gridX = zoomLevelDim - 1; gridX >= 0; --gridX) {
                for (int gridY = zoomLevelDim - 1; gridY >= 0; --gridY) {
                    MapInfo info = mapGrid[gridX][gridY];
                    if (info == null || mapContainsMeaningfulIcons(info.state) != (pass == 1)) continue;
                    drawMap(graphics, info, gridX, gridY, mapTextX, mapTextY, mapTextureScale, playerIconMapId);
                }
            }
        }
        MapAtlasesClient.setWorldMapZoomLevel(1);

        graphics.blit(GuiPipeline.TEXTURED, ATLAS_FOREGROUND, (int) x, (int) y, 0, 0,
                atlasBgScaledSize, atlasBgScaledSize, atlasBgScaledSize, atlasBgScaledSize);

        drawDimensionTooltip(graphics, x, y, atlasBgScaledSize);
        drawMapIconTooltip(graphics, x, y, atlasBgScaledSize);

        // World coordinates under the cursor
        if (mouseX < x + drawnMapBufferSize || mouseY < y + drawnMapBufferSize
                || mouseX > x + atlasBgScaledSize - drawnMapBufferSize
                || mouseY > y + atlasBgScaledSize - drawnMapBufferSize) return;
        if (config() == null || !config().drawWorldMapCoords) return;
        BlockPos cursorBlockPos = getBlockPosForCursor(mouseX, mouseY, zoomLevelDim, currentXCenter, currentZCenter,
                atlasBgScaledSize, x, y, drawnMapBufferSize);
        int targetHeight = config().forceWorldMapScaling >= 95 ? 8 : atlasBgScaledSize + 4;
        MapAtlasesHUD.drawScaledText(graphics, (int) x, (int) y,
                "X: " + cursorBlockPos.getX() + ", Z: " + cursorBlockPos.getZ(),
                config().worldMapCoordsScale, atlasBgScaledSize, targetHeight);
    }

    // ================== Mouse Functions ==================

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (!panning) {
                panning = true;
                lastPanX = event.x() - deltaX;
                lastPanY = event.y() - deltaY;
            }
            panTo(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && panning) {
            panning = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    /** Pans by however far the cursor moved since the last call, one map per PAN_BUCKET pixels. */
    private void panTo(double mouseX, double mouseY) {
        if (!panning) return;
        mouseXOffset += mouseX - lastPanX;
        mouseYOffset += mouseY - lastPanY;
        lastPanX = mouseX;
        lastPanY = mouseY;
        int mapsX = (int) (mouseXOffset / PAN_BUCKET);
        int mapsZ = (int) (mouseYOffset / PAN_BUCKET);
        if (mapsX != 0 || mapsZ != 0) {
            currentXCenter -= mapsX * atlasScale;
            currentZCenter -= mapsZ * atlasScale;
            mouseXOffset -= mapsX * PAN_BUCKET;
            mouseYOffset -= mapsZ * PAN_BUCKET;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        List<String> dims = getDimensions();
        int atlasBgScaledSize = getAtlasBgScaledSize();
        double x = (width / 2.0) - (atlasBgScaledSize / 2.0);
        double y = (height / 2.0) - (atlasBgScaledSize / 2.0);
        int scaledWidth = calcScaledWidth(100);
        // Dimension tabs
        int targetX = (int) x + (int) (29.5 / 32.0 * atlasBgScaledSize);
        if (mouseX >= targetX && mouseX <= targetX + scaledWidth) {
            dimSelectorOffset = Math.max(0,
                    Math.min(dims.size() - MAX_TAB_DISP, dimSelectorOffset + (verticalAmount > 0 ? -1 : 1)));
            return true;
        }
        // Map icon tabs
        List<MapIcon> mapList = getMapIconList();
        targetX = (int) x - (int) (1.0 / 16 * atlasBgScaledSize);
        if (mouseX >= targetX && mouseX <= targetX + scaledWidth) {
            mapIconSelectorOffset = Math.max(0,
                    Math.min(mapList.size() - MAX_TAB_DISP, mapIconSelectorOffset + (verticalAmount > 0 ? -1 : 1)));
            return true;
        }
        // Zoom
        double drawnMapBufferSize = atlasBgScaledSize / 18.0;
        if (mouseX < x + drawnMapBufferSize || mouseY < y + drawnMapBufferSize
                || mouseX > x + atlasBgScaledSize - drawnMapBufferSize
                || mouseY > y + atlasBgScaledSize - drawnMapBufferSize)
            return true;
        zoomValue += (int) (-1 * verticalAmount);
        zoomValue = Math.max(zoomValue, -1 * ZOOM_BUCKET);
        return true;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        rawMouseXMoved = mouseX;
        rawMouseYMoved = mouseY;
        panTo(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (minecraft == null || minecraft.player == null) return false;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
        double mouseX = event.x();
        double mouseY = event.y();
        panning = true;
        lastPanX = mouseX;
        lastPanY = mouseY;
        List<String> dims = getDimensions();
        int atlasBgScaledSize = getAtlasBgScaledSize();
        double x = (width / 2.0) - (atlasBgScaledSize / 2.0);
        double y = (height / 2.0) - (atlasBgScaledSize / 2.0);
        int scaledWidth = calcScaledWidth(100);
        for (int i = 0; i < MAX_TAB_DISP; i++) {
            int targetX = (int) x + (int) (29.5 / 32.0 * atlasBgScaledSize);
            int targetY = (int) y + (int) (i * (4 / 32.0 * atlasBgScaledSize)) + (int) (1.0 / 16.0 * atlasBgScaledSize);
            if (mouseX >= targetX && mouseX <= targetX + scaledWidth
                    && mouseY >= targetY && mouseY <= targetY + scaledWidth) {
                int targetIdx = dimSelectorOffset + i;
                if (targetIdx >= dims.size()) continue;
                String newDim = dims.get(targetIdx);
                currentWorldSelected = newDim;
                int[] coords = getCenterMapCoordsForDimension(newDim);
                currentXCenter = coords[0];
                currentZCenter = coords[1];
                resetView();
            }
        }
        List<MapIcon> mapList = getMapIconList();
        for (int k = 0; k < MAX_TAB_DISP; k++) {
            int targetX = (int) x - (int) (1.0 / 16 * atlasBgScaledSize);
            int targetY = (int) y + (int) (k * (4 / 32.0 * atlasBgScaledSize)) + (int) (1.0 / 16.0 * atlasBgScaledSize);
            if (mouseX >= targetX && mouseX <= targetX + scaledWidth
                    && mouseY >= targetY && mouseY <= targetY + scaledWidth) {
                int targetIdx = mapIconSelectorOffset + k;
                if (targetIdx >= mapList.size()) continue;
                AtlasOverviewData.MapEntry entry = idsToCenters.get(mapList.get(targetIdx).mapId());
                currentXCenter = entry.centerX();
                currentZCenter = entry.centerZ();
                resetView();
            }
        }
        return true;
    }

    private void resetView() {
        mouseXOffset = 0;
        mouseYOffset = 0;
        zoomValue = ZOOM_BUCKET;
    }

    // ================== Drawing Utils ==================

    private void drawMap(GuiGraphicsExtractor graphics, MapInfo info, int gridX, int gridY, double mapTextX,
                         double mapTextY, float mapTextureScale, Optional<Integer> playerIconMapId) {
        if (minecraft == null) return;
        boolean drawPlayerIcons = initialWorldSelected.equals(info.dimension);
        boolean isPlayerMap = playerIconMapId.isPresent() && info.id == playerIconMapId.get();
        MapRenderState renderState = new MapRenderState();
        minecraft.getMapRenderer().extractRenderState(new MapId(info.id), info.state, renderState);
        // Render states come out in the same order as the map's decorations
        Iterator<MapDecoration> decorations = info.state.getDecorations().iterator();
        renderState.decorations.removeIf(d -> {
            if (!decorations.hasNext()) return false;
            Holder<MapDecorationType> type = decorations.next().type();
            // Only the map the player is on shows "player is off this map" markers
            if (isPlayerMap) return false;
            return !isMeaningfulMapIcon(type) || (type.is(MapDecorationTypes.PLAYER) && !drawPlayerIcons);
        });
        // GUI map drawing renders like an item frame and would skip player markers
        for (var decoration : renderState.decorations) {
            decoration.renderOnFrame = true;
        }
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate((float) (mapTextX + (mapTextureScale * 128 * gridX)),
                (float) (mapTextY + (mapTextureScale * 128 * gridY)));
        pose.scale(mapTextureScale, mapTextureScale);
        graphics.map(renderState);
        pose.popMatrix();
    }

    // ================== Other Util Fns ==================

    private List<String> getDimensions() {
        return new ArrayList<>(idsToCenters.values().stream()
                .map(AtlasOverviewData.MapEntry::dimension)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new)));
    }

    private int[] getCenterMapCoordsForDimension(String dim) {
        List<AtlasOverviewData.MapEntry> dimEntries = idsToCenters.values().stream()
                .filter(e -> e.dimension().equals(dim)).toList();
        AtlasOverviewData.MapEntry center = null;
        if (dim.equals(initialWorldSelected)) {
            center = idsToCenters.get(centerMapId);
        }
        if (center == null) {
            // Prefer a map with a point of interest on it
            center = dimEntries.stream().filter(e -> {
                MapItemSavedData state = getClientMapData(e.id());
                return state != null && mapContainsMeaningfulIcons(state);
            }).findFirst().orElse(dimEntries.isEmpty() ? null : dimEntries.getFirst());
        }
        return center == null ? new int[]{currentXCenter, currentZCenter} : new int[]{center.centerX(), center.centerZ()};
    }

    private MapItemSavedData getClientMapData(int id) {
        return minecraft == null || minecraft.level == null ? null : minecraft.level.getMapData(new MapId(id));
    }

    private int getAtlasBgScaledSize() {
        if (minecraft == null) return 16;
        double fraction = config() != null ? config().forceWorldMapScaling / 100.0 : .8;
        return (int) Math.floor(fraction * height);
    }

    private Optional<Integer> getPlayerIconMapId(MapInfo[][] mapGrid) {
        if (!currentWorldSelected.equals(initialWorldSelected) || minecraft == null || minecraft.player == null) {
            return Optional.empty();
        }
        Optional<Integer> returnVal = Optional.empty();
        double minSquaredDist = Double.MAX_VALUE;
        for (MapInfo[] column : mapGrid) {
            for (MapInfo info : column) {
                if (info == null) continue;
                double distX = info.centerX - minecraft.player.getX();
                double distZ = info.centerZ - minecraft.player.getZ();
                double squaredDist = (distX * distX) + (distZ * distZ);
                if (squaredDist < minSquaredDist) {
                    returnVal = Optional.of(info.id);
                    minSquaredDist = squaredDist;
                }
            }
        }
        return returnVal;
    }

    private BlockPos getBlockPosForCursor(int mouseX, int mouseY, int zoomLevelDim, int centerScreenXCenter,
                                          int centerScreenZCenter, int atlasBgScaledSize, double x, double y,
                                          double buffer) {
        double relX = mapRangeValueToAnother(mouseX, x + buffer, x + atlasBgScaledSize - buffer, -1.0, 1.0);
        double relZ = mapRangeValueToAnother(mouseY, y + buffer, y + atlasBgScaledSize - buffer, -1.0, 1.0);
        return new BlockPos(
                (int) (Math.floor(relX * zoomLevelDim * (atlasScale / 2.0)) + centerScreenXCenter),
                255,
                (int) (Math.floor(relZ * zoomLevelDim * (atlasScale / 2.0)) + centerScreenZCenter));
    }

    private boolean mapContainsMeaningfulIcons(MapItemSavedData state) {
        for (MapDecoration decoration : state.getDecorations()) {
            if (isMeaningfulMapIcon(decoration.type())) return true;
        }
        return false;
    }

    private static boolean isMeaningfulMapIcon(Holder<MapDecorationType> type) {
        return !type.is(MapDecorationTypes.PLAYER_OFF_MAP) && !type.is(MapDecorationTypes.PLAYER_OFF_LIMITS);
    }

    /** Markers worth listing as bookmarks: anything that isn't a player or an item frame. */
    private static boolean isPointOfInterest(Holder<MapDecorationType> type) {
        return type.value().showOnItemFrame() && !type.is(MapDecorationTypes.FRAME);
    }

    /** Position of a map on a grid where (0,0) is the map at the centre of the world. */
    private static Vector2i blockPosToMapTile(int x, int z, int mapSize) {
        int origin = (mapSize / 2) - 64; // The block at the centre of the (0,0) map
        return new Vector2i(Math.floorDiv(x - origin, mapSize), Math.floorDiv(z - origin, mapSize));
    }

    /** The atlas's maps that fall inside the visible region, placed on the grid. */
    private MapInfo[][] createMapGrid(String dimension, int regionX, int regionY, int size) {
        MapInfo[][] result = new MapInfo[size][size];
        for (AtlasOverviewData.MapEntry entry : idsToCenters.values()) {
            if (!dimension.equals(entry.dimension())) continue;
            MapItemSavedData state = getClientMapData(entry.id());
            if (state == null) continue;
            Vector2i tile = blockPosToMapTile(entry.centerX(), entry.centerZ(), atlasScale);
            tile.x -= regionX;
            tile.y -= regionY;
            if (tile.x >= 0 && tile.y >= 0 && tile.x < size && tile.y < size) {
                result[tile.x][tile.y] = new MapInfo(entry.id(), dimension, entry.centerX(), entry.centerZ(), state);
            }
        }
        return result;
    }

    private int getZoomLevelDim() {
        int zoomLevel = round(zoomValue, ZOOM_BUCKET) / ZOOM_BUCKET;
        zoomLevel = Math.max(zoomLevel, 0);
        return (2 * zoomLevel) + 1;
    }

    private double mapRangeValueToAnother(double input, double inputStart, double inputEnd, double outputStart,
                                          double outputEnd) {
        double slope = (outputEnd - outputStart) / (inputEnd - inputStart);
        return outputStart + slope * (input - inputStart);
    }

    private int round(int num, int mod) {
        int t = num % mod;
        if (t < (int) Math.floor(mod / 2.0))
            return num - t;
        else
            return num + mod - t;
    }

    private int calcScaledWidth(int rawWidth) {
        return rawWidth * height / 1080;
    }

    private static String firstCharCapitalize(String source) {
        char[] array = source.toLowerCase(Locale.ROOT).toCharArray();
        if (array.length == 0) return source;
        array[0] = Character.toUpperCase(array[0]);
        for (int j = 1; j < array.length; j++) {
            if (Character.isWhitespace(array[j - 1])) {
                array[j] = Character.toUpperCase(array[j]);
            }
        }
        return new String(array);
    }

    // ================== Dimension Selectors ==================

    private void drawDimensionTooltip(GuiGraphicsExtractor graphics, double x, double y, int atlasBgScaledSize) {
        List<String> dimensions = getDimensions();
        int scaledWidth = calcScaledWidth(100);
        for (int i = 0; i < MAX_TAB_DISP; i++) {
            double tabX = x + (int) (29.5 / 32.0 * atlasBgScaledSize);
            double tabY = y + (int) (i * (4 / 32.0 * atlasBgScaledSize)) + (int) (1.0 / 16.0 * atlasBgScaledSize);
            if (rawMouseXMoved >= tabX && rawMouseXMoved <= tabX + scaledWidth
                    && rawMouseYMoved >= tabY && rawMouseYMoved <= tabY + scaledWidth) {
                int targetIdx = dimSelectorOffset + i;
                if (targetIdx >= dimensions.size()) continue;
                Identifier dimRegistry = Identifier.parse(dimensions.get(targetIdx));
                String dimName = dimRegistry.getNamespace().equals("minecraft")
                        ? dimRegistry.getPath().replace("_", " ")
                        : dimRegistry.toString().replace("_", " ").replace(":", " ");
                graphics.setTooltipForNextFrame(font, Component.literal(firstCharCapitalize(dimName)),
                        (int) rawMouseXMoved, (int) rawMouseYMoved);
                return;
            }
        }
    }

    private void drawDimensionSelectors(GuiGraphicsExtractor graphics, double x, double y, int atlasBgScaledSize) {
        List<String> dimensions = getDimensions();
        for (int i = 0; i < MAX_TAB_DISP; i++) {
            int targetIdx = dimSelectorOffset + i;
            if (targetIdx >= dimensions.size()) continue;
            String dim = dimensions.get(targetIdx);
            int scaledWidth = calcScaledWidth(100);
            Identifier selectionPage = dim.equals(currentWorldSelected) ? PAGE_SELECTED : PAGE_UNSELECTED;
            graphics.blit(GuiPipeline.TEXTURED, selectionPage,
                    (int) x + (int) (29.5 / 32.0 * atlasBgScaledSize),
                    (int) y + (int) (i * (4 / 32.0 * atlasBgScaledSize)) + (int) (1.0 / 16.0 * atlasBgScaledSize),
                    0, 0, scaledWidth, scaledWidth, scaledWidth, scaledWidth);
            Identifier dimensionPage = switch (dim) {
                case "minecraft:overworld" -> PAGE_OVERWORLD;
                case "minecraft:the_nether" -> PAGE_NETHER;
                case "minecraft:the_end" -> PAGE_END;
                default -> PAGE_OTHER;
            };
            scaledWidth = calcScaledWidth(75);
            graphics.blit(GuiPipeline.TEXTURED, dimensionPage,
                    (int) x + (int) (30.0 / 32.0 * atlasBgScaledSize),
                    (int) y + (int) (i * (4 / 32.0 * atlasBgScaledSize)) + (int) (4.0 / 64.0 * atlasBgScaledSize),
                    0, 0, scaledWidth, scaledWidth, scaledWidth, scaledWidth);
        }
    }

    // ================== Map Icon Selectors ==================

    private List<MapIcon> getMapIconList() {
        List<MapIcon> icons = new ArrayList<>();
        for (AtlasOverviewData.MapEntry entry : idsToCenters.values()) {
            if (!currentWorldSelected.equals(entry.dimension())) continue;
            MapItemSavedData state = getClientMapData(entry.id());
            if (state == null) continue;
            for (MapDecoration decoration : state.getDecorations()) {
                if (isPointOfInterest(decoration.type())) {
                    icons.add(new MapIcon(entry.id(), decoration));
                }
            }
        }
        return icons;
    }

    private void drawMapIconSelectors(GuiGraphicsExtractor graphics, double x, double y, int atlasBgScaledSize) {
        int scaledWidth = calcScaledWidth(100);
        List<MapIcon> mapList = getMapIconList();
        for (int k = 0; k < MAX_TAB_DISP; k++) {
            int targetIdx = mapIconSelectorOffset + k;
            if (targetIdx >= mapList.size()) continue;
            MapIcon icon = mapList.get(targetIdx);
            AtlasOverviewData.MapEntry entry = idsToCenters.get(icon.mapId());
            boolean selected = currentXCenter == entry.centerX() && currentZCenter == entry.centerZ();
            int tabX = (int) x - (int) (1.0 / 16 * atlasBgScaledSize);
            int tabY = (int) y + (int) (k * (4 / 32.0 * atlasBgScaledSize)) + (int) (1.0 / 16.0 * atlasBgScaledSize);
            // Tab, mirrored to face left
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(tabX + scaledWidth, tabY);
            pose.scale(-1, 1);
            graphics.blit(GuiPipeline.TEXTURED, selected ? PAGE_SELECTED : PAGE_UNSELECTED, 0, 0, 0, 0,
                    scaledWidth, scaledWidth, scaledWidth, scaledWidth);
            pose.popMatrix();
            // The marker itself
            MapDecoration decoration = icon.decoration();
            var sprite = graphics.getSprite(new SpriteId(Sheets.MAP_DECORATIONS_SHEET, decoration.getSpriteLocation()));
            int iconSize = Math.max(1, (int) (0.5f * scaledWidth));
            pose.pushMatrix();
            pose.translate((float) x, (float) (y + (int) (k * (4 / 32.0 * atlasBgScaledSize))
                    + (int) (1.75 / 16.0 * atlasBgScaledSize)));
            pose.rotate((float) Math.toRadians(decoration.rot() * 360 / 16.0F));
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite, -iconSize / 2, -iconSize / 2, iconSize, iconSize);
            pose.popMatrix();
        }
    }

    private void drawMapIconTooltip(GuiGraphicsExtractor graphics, double x, double y, int atlasBgScaledSize) {
        int scaledWidth = calcScaledWidth(100);
        List<MapIcon> mapList = getMapIconList();
        for (int k = 0; k < MAX_TAB_DISP; k++) {
            int targetIdx = mapIconSelectorOffset + k;
            if (targetIdx >= mapList.size()) continue;
            int tabX = (int) x - (int) (1.0 / 16 * atlasBgScaledSize);
            int tabY = (int) y + (int) (k * (4 / 32.0 * atlasBgScaledSize)) + (int) (1.0 / 16.0 * atlasBgScaledSize);
            if (rawMouseXMoved < tabX || rawMouseXMoved > tabX + scaledWidth
                    || rawMouseYMoved < tabY || rawMouseYMoved > tabY + scaledWidth) continue;
            MapIcon icon = mapList.get(targetIdx);
            MapDecoration decoration = icon.decoration();
            AtlasOverviewData.MapEntry entry = idsToCenters.get(icon.mapId());
            Component name = decoration.name().orElseGet(() -> Component.literal(firstCharCapitalize(
                    decoration.type().value().assetId().getPath().replace("_", " "))));
            int blockX = (int) (entry.centerX() - (atlasScale / 2.0d) + ((atlasScale / 2.0d) * ((decoration.x() + 128) / 128.0d)));
            int blockZ = (int) (entry.centerZ() - (atlasScale / 2.0d) + ((atlasScale / 2.0d) * ((decoration.y() + 128) / 128.0d)));
            Component coords = Component.literal("X: " + blockX + ", Z: " + blockZ).withStyle(ChatFormatting.GRAY);
            graphics.setComponentTooltipForNextFrame(font, List.of(name, coords), (int) rawMouseXMoved, (int) rawMouseYMoved);
            return;
        }
    }
}
