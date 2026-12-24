package org.bruskych.finesse_races.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;

import org.bruskych.finesse_races.client.gui.screens.RaceSelectionScreen;
import org.bruskych.finesse_races.client.gui.screens.StandingSleepScreen;
import org.bruskych.finesse_races.client.render.player.CustomSkinClientManager;
import org.bruskych.finesse_races.client.vfx.core.RaceVfxRegistry;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_regen.RegenReserveManager;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_sleep.StandingSleepManager;
import org.bruskych.finesse_races.gameplay.abilities.core.psychosis.PsychosisManager;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;
import org.bruskych.finesse_races.gameplay.races.vfx.IVfxEffectConfig;
import org.bruskych.finesse_races.gameplay.races.vfx.VfxTrigger;

import java.util.Map;
import java.util.UUID;

/**
 * Client-side packet handler (Client-side network packet handler).
 * Isolates the execution of client-side-only code from general network packets.
 * Methods will be added here for:
 * - Opening other interfaces
 * - Synchronizing and updating the custom HUD (ability cooldowns)
 * - Spawning unique particles
 * - Playing client-side visual and sound effects
 */
public class ClientPacketHandler {

    /**
     * Opens the Race Selection GUI screen.
     */
    public static void openRaceScreen() {
        Minecraft.getInstance().setScreen(new RaceSelectionScreen());
    }

    /**
     * Updates a player's cached race on the client and triggers an immediate dimension refresh.
     *
     * @param playerUUID The unique identifier of the target player.
     * @param raceId     The race ID received from the server, or "none" to clear it.
     */
    public static void handleSyncPlayerRace(UUID playerUUID, String raceId) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.level != null ? mc.level.getPlayerByUUID(playerUUID) : null;
        AbstractRace race = "none".equals(raceId) ? null : RaceManager.getRace(raceId);
        RaceManager.setClientPlayerRace(playerUUID, player, race);
    }

    /**
     * Updates the local player's cached regeneration reserve values on the client.
     */
    public static void handleSyncRegenReserve(float reserve, float maxReserve) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            RegenReserveManager.setClientReserve(mc.player.getUUID(), reserve, maxReserve);
        }
    }

    /**
     * Dispatches an incoming race VFX trigger on the client for the matching player.
     */
    public static void handleTriggerRaceVfx(
            UUID playerUUID,
            VfxTrigger trigger,
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Player player = mc.level.getPlayerByUUID(playerUUID);
        if (!(player instanceof AbstractClientPlayer clientPlayer)) return;

        AbstractRace race = RaceManager.getRaceOfPlayer(clientPlayer);
        if (race == null) return;

        for (IVfxEffectConfig config : race.getVfxProfile().getEffects(trigger)) {
            RaceVfxRegistry.dispatch(clientPlayer, race, config, x, y, z, bodyYaw, headYaw, headPitch);
        }
    }

    /**
     * Applies a player's synced custom skin textures on the client.
     */
    public static void handleSyncCustomSkins(UUID playerUUID, Map<String, byte[]> skins) {
        CustomSkinClientManager.applySyncedSkins(playerUUID, skins);
    }

    /**
     * Updates a player's synced bedless sleep state and opens/closes {@link StandingSleepScreen} for the local player.
     */
    public static void handleSyncStandingSleep(UUID playerUUID, boolean sleeping) {
        StandingSleepManager.setClientSleeping(playerUUID, sleeping);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(playerUUID)) {
            if (sleeping) {
                mc.setScreen(new StandingSleepScreen());
            } else if (mc.screen instanceof StandingSleepScreen sleepScreen) {
                sleepScreen.closeFromServer();
            }
        }
    }

    /**
     * Updates a player's synced psychosis intensity on the client.
     */
    public static void handleSyncPsychosis(UUID playerUUID, float intensity) {
        PsychosisManager.setClientIntensity(playerUUID, intensity);
    }
}