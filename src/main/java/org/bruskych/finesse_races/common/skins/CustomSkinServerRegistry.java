package org.bruskych.finesse_races.common.skins;

import net.minecraft.server.level.ServerPlayer;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.SyncCustomSkinsS2CPacket;
import org.bruskych.finesse_races.core.FRConfig;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side registry storing validated custom race skin PNG bytes per online player.
 * Broadcasts updates to tracking clients and cleans up automatically on disconnect or server stop.
 */
public final class CustomSkinServerRegistry {

    // Minimum interval between uploads from the same player (60 ticks = 3 seconds)
    private static final long UPLOAD_COOLDOWN_TICKS = 60L;

    // Maps player UUID -> ("raceId/partName" -> validated PNG bytes)
    private static final Map<UUID, Map<String, byte[]>> PLAYER_SKINS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_UPLOAD_TIME = new ConcurrentHashMap<>();

    /**
     * Prevents instantiation of this static registry.
     */
    private CustomSkinServerRegistry() {
    }

    /**
     * Validates and stores a player's uploaded custom skins, then broadcasts them
     * to the player and all nearby tracking clients.
     */
    public static void handleUpload(ServerPlayer player, Map<String, byte[]> skins) {
        if (!FRConfig.COMMON.allowCustomPlayerSkins.get()) {
            return;
        }

        UUID uuid = player.getUUID();
        long now = player.level().getGameTime();
        Long lastUpload = LAST_UPLOAD_TIME.get(uuid);
        if (lastUpload != null && (now - lastUpload) < UPLOAD_COOLDOWN_TICKS) {
            return;
        }

        if (!CustomSkinValidator.isValidBundle(skins)) {
            return;
        }

        LAST_UPLOAD_TIME.put(uuid, now);

        if (skins.isEmpty()) {
            PLAYER_SKINS.remove(uuid);
        } else {
            PLAYER_SKINS.put(uuid, new HashMap<>(skins));
        }

        FRNetwork.sendToTrackingAndSelf(new SyncCustomSkinsS2CPacket(uuid, skins), player);
    }

    /**
     * Sends the target player's cached custom skins (if any) to a newly tracking observer.
     */
    public static void syncToTracker(ServerPlayer target, ServerPlayer tracker) {
        if (!FRConfig.COMMON.allowCustomPlayerSkins.get()) {
            return;
        }
        Map<String, byte[]> skins = PLAYER_SKINS.get(target.getUUID());
        if (skins != null && !skins.isEmpty()) {
            FRNetwork.sendToPlayer(new SyncCustomSkinsS2CPacket(target.getUUID(), skins), tracker);
        }
    }

    /**
     * Removes a disconnecting player's custom skins and cooldown state from server memory.
     */
    public static void removePlayer(UUID playerUuid) {
        PLAYER_SKINS.remove(playerUuid);
        LAST_UPLOAD_TIME.remove(playerUuid);
    }

    /**
     * Clears all stored custom skins when the server stops.
     */
    public static void clearAll() {
        PLAYER_SKINS.clear();
        LAST_UPLOAD_TIME.clear();
    }

    /**
     * Returns an unmodifiable view of a player's stored skins (empty if none).
     */
    public static Map<String, byte[]> getSkins(UUID playerUuid) {
        return PLAYER_SKINS.getOrDefault(playerUuid, Collections.emptyMap());
    }
}