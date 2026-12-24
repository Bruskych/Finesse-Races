package org.bruskych.finesse_races.client.events;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.client.gui.screens.RaceSelectionScreen;
import org.bruskych.finesse_races.client.render.player.CustomSkinClientManager;
import org.bruskych.finesse_races.client.render.player.RaceSkinResolver;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_regen.RegenReserveManager;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_sleep.StandingSleepManager;
import org.bruskych.finesse_races.gameplay.abilities.core.psychosis.PsychosisManager;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;

/**
 * Handles strictly client-side Forge events.
 * This class is only loaded on the physical client (Dist.CLIENT),
 * preventing crashes on dedicated servers.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class FRClientEvents {

    /**
     * Intercepts the rendering of all HUD overlays (hotbar, health, crosshair, etc.).
     * If the RaceSelectionScreen is open, it cancels the rendering, simulating F1 mode.
     */
    @SubscribeEvent
    public static void onRenderGuiOverlay(RenderGuiOverlayEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof RaceSelectionScreen) {
            event.setCanceled(true);
        }
    }

    /**
     * Cleans up cached textures and race data when a player leaves the client world
     * (e.g., disconnects or walks out of render distance), preventing memory from growing over time.
     */
    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Player player) {
            RaceSkinResolver.removePlayer(player.getUUID());
            // Keep our own cached race when changing dimensions; only evict other players
            if (player != Minecraft.getInstance().player) {
                RaceManager.removeClientPlayer(player.getUUID());
                CustomSkinClientManager.releasePlayerTextures(player.getUUID());
                StandingSleepManager.removeClientPlayer(player.getUUID());
                PsychosisManager.removeClientPlayer(player.getUUID());
            }
        }
    }

    /**
     * Clears the entire resolved race texture cache when the local client disconnects
     * from a server or exits a singleplayer world.
     */
    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RaceSkinResolver.clearCache();
        RegenReserveManager.clearClientCache();
        CustomSkinClientManager.clearAll();
        StandingSleepManager.clearClientState();
        PsychosisManager.clearClientState();
    }

    /**
     * Uploads the local player's custom skins from disk when joining a world or server.
     */
    @SubscribeEvent
    public static void onClientLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        CustomSkinClientManager.uploadLocalSkinsIfConnected();
    }
}