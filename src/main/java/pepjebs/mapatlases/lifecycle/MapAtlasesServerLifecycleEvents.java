package pepjebs.mapatlases.lifecycle;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.AtlasContents;
import pepjebs.mapatlases.networking.ActiveMapPayload;
import pepjebs.mapatlases.networking.OpenAtlasPayload;
import pepjebs.mapatlases.screen.AtlasMenuProvider;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class MapAtlasesServerLifecycleEvents {

    /** What we last told each player's client, so it is only re-synced when something changes. */
    private record SyncState(ServerPlayer player, ResourceKey<Level> dimension, int activeMapId) {}

    private static final Map<UUID, SyncState> playerSyncState = new HashMap<>();

    // ================== Opening the atlas ==================

    public static void openGuiEvent(OpenAtlasPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayer player = context.player();
        ItemStack atlas = MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(player);
        if (AtlasMenuProvider.canOpen(atlas)) {
            openAtlasScreen(player, atlas, false);
        }
    }

    /**
     * @param sendMaps true when the atlas isn't the player's own (a lectern), so their client won't have its maps yet
     */
    public static void openAtlasScreen(ServerPlayer player, ItemStack atlas, boolean sendMaps) {
        if (!AtlasMenuProvider.canOpen(atlas)) return;
        if (sendMaps) {
            for (var info : MapAtlasesAccessUtils.getAllMapInfoFromAtlas(player.level(), atlas).entrySet()) {
                sendFullMap(player, info.getKey(), info.getValue());
            }
        }
        player.openMenu(new AtlasMenuProvider(atlas));
    }

    // ================== Syncing maps to the client ==================

    public static void mapAtlasPlayerJoin(ServerPlayer player) {
        // Make sure the next tick does a full sync
        playerSyncState.remove(player.getUUID());
    }

    public static void forgetPlayer(ServerPlayer player) {
        playerSyncState.remove(player.getUUID());
    }

    /** Send a map's full contents. The vanilla update packet only carries what changed since the last one. */
    private static void sendFullMap(ServerPlayer player, int mapId, MapItemSavedData data) {
        List<MapDecoration> decorations = new ArrayList<>();
        data.getDecorations().forEach(decorations::add);
        player.connection.send(new ClientboundMapItemDataPacket(new MapId(mapId), data.scale, data.locked, decorations,
                new MapItemSavedData.MapPatch(0, 0, 128, 128, data.colors.clone())));
    }

    private static void sendAllMaps(ServerPlayer player, ItemStack atlas) {
        for (var info : MapAtlasesAccessUtils.getAllMapInfoFromAtlas(player.level(), atlas).entrySet()) {
            MapItemSavedData data = info.getValue();
            data.tickCarriedBy(player, atlas, null);
            data.getHoldingPlayer(player);
            sendFullMap(player, info.getKey(), data);
        }
    }

    public static void mapAtlasServerTick(MinecraftServer server) {
        Set<UUID> seenPlayers = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            seenPlayers.add(player.getUUID());
            if (player.isRemoved() || player.hasDisconnected()) continue;
            ItemStack atlas = MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(player);
            if (atlas.isEmpty()) {
                deactivate(player);
                continue;
            }
            ServerLevel level = player.level();
            Map<Integer, MapItemSavedData> currentMapInfos = MapAtlasesAccessUtils.getCurrentDimMapInfoFromAtlas(level, atlas);
            Map.Entry<Integer, MapItemSavedData> activeInfo =
                    MapAtlasesAccessUtils.getActiveAtlasMapStateServer(currentMapInfos, player);
            relayActiveMapIdToPlayerClient(activeInfo, player, atlas);
            if (activeInfo == null) {
                maybeCreateNewMapEntry(player, atlas, 0, Mth.floor(player.getX()), Mth.floor(player.getZ()));
                continue;
            }
            MapItemSavedData activeState = activeInfo.getValue();
            int playX = player.blockPosition().getX();
            int playZ = player.blockPosition().getZ();
            byte scale = activeState.scale;
            int scaleWidth = (1 << scale) * 128;
            List<int[]> discoveringEdges = getPlayerDiscoveringMapEdges(
                    activeState.centerX, activeState.centerZ, scaleWidth, playX, playZ);

            // Existing maps next to the player that they're about to walk into
            List<MapItemSavedData> nearbyExistentMaps = currentMapInfos.values().stream()
                    .filter(d -> discoveringEdges.stream().anyMatch(edge -> edge[0] == d.centerX && edge[1] == d.centerZ))
                    .toList();
            // Player markers + client sync for every map in this dimension
            for (var mapInfo : currentMapInfos.entrySet()) {
                updateMapDataForPlayer(mapInfo.getKey(), mapInfo.getValue(), player, atlas);
            }
            // Updating map colours is the expensive part, so (like vanilla) only do two maps a tick
            updateMapColorsForPlayer(activeState, player);
            if (!nearbyExistentMaps.isEmpty()) {
                updateMapColorsForPlayer(nearbyExistentMaps.get(server.getTickCount() % nearbyExistentMaps.size()), player);
            }

            // Create new map entries as the player explores
            if (MapAtlasesMod.CONFIG != null && !MapAtlasesMod.CONFIG.enableEmptyMapEntryAndFill) continue;
            boolean isPlayerOutsideAllMapRegions =
                    MapAtlasesAccessUtils.distanceBetweenMapStateAndPlayer(activeState, player) > scaleWidth;
            if (isPlayerOutsideAllMapRegions) {
                maybeCreateNewMapEntry(player, atlas, scale, Mth.floor(player.getX()), Mth.floor(player.getZ()));
            }
            discoveringEdges.removeIf(e -> nearbyExistentMaps.stream().anyMatch(d -> d.centerX == e[0] && d.centerZ == e[1]));
            for (int[] p : discoveringEdges) {
                maybeCreateNewMapEntry(player, atlas, scale, p[0], p[1]);
            }
        }
        playerSyncState.keySet().removeIf(uuid -> !seenPlayers.contains(uuid));
    }

    private static void updateMapDataForPlayer(int mapId, MapItemSavedData data, ServerPlayer player, ItemStack atlas) {
        data.tickCarriedBy(player, atlas, null);
        Packet<?> packet = data.getUpdatePacket(new MapId(mapId), player);
        if (packet != null) {
            player.connection.send(packet);
        }
    }

    private static void updateMapColorsForPlayer(MapItemSavedData state, ServerPlayer player) {
        ((MapItem) Items.FILLED_MAP).update(player.level(), player, state);
    }

    private static void deactivate(ServerPlayer player) {
        SyncState previous = playerSyncState.get(player.getUUID());
        if (previous != null && previous.activeMapId() != -1) {
            ServerPlayNetworking.send(player, new ActiveMapPayload(-1));
            playerSyncState.put(player.getUUID(), new SyncState(player, previous.dimension(), -1));
        }
    }

    private static void relayActiveMapIdToPlayerClient(
            Map.Entry<Integer, MapItemSavedData> activeInfo, ServerPlayer player, ItemStack atlas) {
        int activeId = activeInfo != null ? activeInfo.getKey() : -1;
        SyncState previous = playerSyncState.get(player.getUUID());
        // A new client level (join, respawn, dimension change) or a newly picked-up atlas needs every map again
        boolean needsFullSync = previous == null
                || previous.player() != player
                || !previous.dimension().equals(player.level().dimension())
                || (previous.activeMapId() == -1 && activeId != -1);
        if (needsFullSync && activeId != -1) {
            sendAllMaps(player, atlas);
        }
        if (previous == null || needsFullSync || previous.activeMapId() != activeId) {
            ServerPlayNetworking.send(player, new ActiveMapPayload(activeId));
        }
        playerSyncState.put(player.getUUID(), new SyncState(player, player.level().dimension(), activeId));
    }

    private static void maybeCreateNewMapEntry(ServerPlayer player, ItemStack atlas, int scale, int destX, int destZ) {
        AtlasContents contents = MapAtlasesAccessUtils.getContents(atlas);
        if (contents == null) {
            // An "inactive" atlas gets some free empty maps when first used
            int pity = MapAtlasesMod.CONFIG != null ? MapAtlasesMod.CONFIG.pityActivationMapCount : 1;
            contents = new AtlasContents(List.of(), pity);
            MapAtlasesAccessUtils.setContents(atlas, contents);
        }
        boolean bypassEmptyMaps = MapAtlasesMod.CONFIG != null && !MapAtlasesMod.CONFIG.requireEmptyMapsToExpand;
        if (contents.emptyMaps() <= 0 && !player.isCreative() && !bypassEmptyMaps) return;
        if (!player.isCreative() && !bypassEmptyMaps) {
            contents = contents.withEmptyMaps(contents.emptyMaps() - 1);
        }
        ItemStack newMap = MapItem.create(player.level(), destX, destZ, (byte) scale, true, false);
        MapId newId = newMap.get(DataComponents.MAP_ID);
        if (newId == null) return;
        MapAtlasesAccessUtils.setContents(atlas, contents.withMapAdded(newId.id()));
        MapItemSavedData data = MapAtlasesAccessUtils.getMapData(player.level(), newId.id());
        if (data != null) {
            data.tickCarriedBy(player, atlas, null);
            data.getHoldingPlayer(player);
            sendFullMap(player, newId.id(), data);
        }
        player.level().playSound(null, player.blockPosition(), MapAtlasesMod.ATLAS_CREATE_MAP_SOUND_EVENT,
                SoundSource.PLAYERS, MapAtlasesMod.soundScalar(), 1.0F);
    }

    /** Centres of the neighbouring maps whose area the player is about to reach. */
    private static List<int[]> getPlayerDiscoveringMapEdges(int xCenter, int zCenter, int width, int xPlayer, int zPlayer) {
        int halfWidth = width / 2;
        List<int[]> results = new ArrayList<>();
        for (int i = -1; i < 2; i++) {
            for (int j = -1; j < 2; j++) {
                if (i == 0 && j == 0) continue;
                int qI = xCenter;
                int qJ = zCenter;
                if (i == -1 && xPlayer - 128 < xCenter - halfWidth) {
                    qI -= width;
                } else if (i == 1 && xPlayer + 128 > xCenter + halfWidth) {
                    qI += width;
                }
                if (j == -1 && zPlayer - 128 < zCenter - halfWidth) {
                    qJ -= width;
                } else if (j == 1 && zPlayer + 128 > zCenter + halfWidth) {
                    qJ += width;
                }
                int finalQI = qI;
                int finalQJ = qJ;
                if ((qI != xCenter || qJ != zCenter)
                        && results.stream().noneMatch(p -> p[0] == finalQI && p[1] == finalQJ)) {
                    results.add(new int[]{qI, qJ});
                }
            }
        }
        return results;
    }
}
