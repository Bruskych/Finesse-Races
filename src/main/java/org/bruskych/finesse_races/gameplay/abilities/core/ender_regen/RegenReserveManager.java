package org.bruskych.finesse_races.gameplay.abilities.core.ender_regen;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.SyncRegenReserveS2CPacket;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages per-player regeneration reserve values separately on the logical server and client.
 * Handles NBT persistence and on-change network synchronization.
 */
public final class RegenReserveManager {

    public static final String NBT_REGEN_RESERVE = "finesse_regen_reserve";

    // Separate server and client caches to prevent thread races in singleplayer
    private static final Map<UUID, Float> SERVER_RESERVES = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> CLIENT_RESERVES = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> CLIENT_MAX_RESERVES = new ConcurrentHashMap<>();

    /**
     * Prevents instantiation of this utility manager.
     */
    private RegenReserveManager() {
    }

    /**
     * Returns the current regeneration reserve for the given player on their active logical side.
     */
    public static float getReserve(Player player) {
        if (player == null) return 0.0F;
        boolean isClient = player.level() != null && player.level().isClientSide();
        return (isClient ? CLIENT_RESERVES : SERVER_RESERVES).getOrDefault(player.getUUID(), 0.0F);
    }

    /**
     * Returns the synced maximum reserve capacity on the client (defaults to 20.0).
     */
    public static float getClientMaxReserve(Player player) {
        if (player == null) return 20.0F;
        return CLIENT_MAX_RESERVES.getOrDefault(player.getUUID(), 20.0F);
    }

    /**
     * Updates a player's reserve on the server, persists it to NBT, and syncs to the client if changed.
     */
    public static void setReserve(Player player, float value, float maxReserve) {
        if (player == null || player.level().isClientSide()) return;

        float clamped = Mth.clamp(value, 0.0F, maxReserve);
        // Snap tiny floating-point leftovers directly to 0 so the HUD never gets stuck at 0.5 cell
        if (clamped < 0.01F) {
            clamped = 0.0F;
        }

        Float previous = SERVER_RESERVES.put(player.getUUID(), clamped);
        player.getPersistentData().putFloat(NBT_REGEN_RESERVE, clamped);

        // Always sync when reaching 0.0F or when value changed noticeably
        boolean reachedZero = clamped == 0.0F && previous != null && previous > 0.0F;
        if ((previous == null || reachedZero || Math.abs(previous - clamped) > 0.001F)
                && player instanceof ServerPlayer serverPlayer) {
            FRNetwork.sendToPlayer(new SyncRegenReserveS2CPacket(clamped, maxReserve), serverPlayer);
        }
    }

    /**
     * Adds a positive or negative delta to the player's reserve on the server.
     */
    public static void addReserve(Player player, float delta, float maxReserve) {
        setReserve(player, getReserve(player) + delta, maxReserve);
    }

    /**
     * Loads a player's saved reserve from persistent NBT when they join the server.
     */
    public static void loadPlayerReserve(Player player) {
        float saved = player.getPersistentData().getFloat(NBT_REGEN_RESERVE);
        SERVER_RESERVES.put(player.getUUID(), Math.max(0.0F, saved));
    }

    /**
     * Sends the player's current reserve and max capacity to their client.
     */
    public static void syncToClient(ServerPlayer player, float maxReserve) {
        float current = Mth.clamp(SERVER_RESERVES.getOrDefault(player.getUUID(), 0.0F), 0.0F, maxReserve);
        FRNetwork.sendToPlayer(new SyncRegenReserveS2CPacket(current, maxReserve), player);
    }

    /**
     * Updates the local client-side reserve cache from an incoming server packet.
     */
    public static void setClientReserve(UUID playerUUID, float reserve, float maxReserve) {
        CLIENT_RESERVES.put(playerUUID, reserve);
        CLIENT_MAX_RESERVES.put(playerUUID, maxReserve);
    }

    /**
     * Removes a disconnected player from the server reserve cache.
     */
    public static void unloadPlayerReserve(Player player) {
        SERVER_RESERVES.remove(player.getUUID());
    }

    /**
     * Clears all client-side cached reserves when disconnecting from a world or server.
     */
    public static void clearClientCache() {
        CLIENT_RESERVES.clear();
        CLIENT_MAX_RESERVES.clear();
    }

    /**
     * Clears all server-side cached reserves when the server shuts down.
     */
    public static void clearServerCache() {
        SERVER_RESERVES.clear();
    }
}