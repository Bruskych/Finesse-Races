package org.bruskych.finesse_races.core.events;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import org.bruskych.finesse_races.common.commands.StarterKitCommand;
import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.OpenRaceScreenS2CPacket;
import org.bruskych.finesse_races.common.network.SyncPlayerRaceS2CPacket;
import org.bruskych.finesse_races.common.network.SyncStarterKitsS2CPacket;
import org.bruskych.finesse_races.common.skins.CustomSkinServerRegistry;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.core.telemetry.TelemetryManager;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_regen.RegenReserveManager;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_sleep.StandingSleepManager;
import org.bruskych.finesse_races.gameplay.conditions.PlayerConditionHandler;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceAttributeManager;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;
import org.bruskych.finesse_races.gameplay.starter.StarterKitHandler;
import org.bruskych.finesse_races.gameplay.starter.StarterKitManager;

import java.util.Objects;

import static org.bruskych.finesse_races.core.FinesseRaces.LOGGER;

/**
 * Main Forge event listener.
 * Acts as a bridge between the game and the mod logic,
 * processing server-side player ticks and filtering out the client side
 * to prevent desynchronization.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID)
public class FRServerEvents {

    /**
     * Triggered when the server is starting up.
     */
    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("The server starts up alongside Finesse Races.");
    }

    /**
     * Triggered when a player logs into the server.
     * Synchronizes starter kits and opens the race selection screen if needed.
     */
    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            RaceManager.loadPlayerRace(serverPlayer);

            RegenReserveManager.loadPlayerReserve(serverPlayer);

            // Sync starter kits before opening the race selection screen
            FRNetwork.sendToPlayer(new SyncStarterKitsS2CPacket(StarterKitManager.getAllKitsForSync()), serverPlayer);

            AbstractRace race = RaceManager.getRaceOfPlayer(serverPlayer);
            if (race != null) {
                serverPlayer.getPersistentData().putBoolean(StarterKitHandler.NBT_STARTER_KIT_GIVEN, true);
                RaceAttributeManager.applyRaceAttributes(serverPlayer, race);
                serverPlayer.refreshDimensions();
                FRNetwork.sendToTrackingAndSelf(new SyncPlayerRaceS2CPacket(serverPlayer.getUUID(), race.getId()), serverPlayer);
                if (race.getFoodSystemModifier() != null) {
                    RegenReserveManager.syncToClient(serverPlayer, race.getFoodSystemModifier().getMaxReserve());
                }
            } else {
                // Set the selecting state explicitly when forcing the screen open on join
                PlayerConditionHandler.setSelectingRace(serverPlayer, true);
                FRNetwork.sendToPlayer(new OpenRaceScreenS2CPacket(), serverPlayer);
            }
        }
    }

    /**
     * Triggered when a player disconnects from the server.
     * Removes the selecting state and unloads race data.
     */
    @SubscribeEvent
    public static void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RegenReserveManager.unloadPlayerReserve(player);
            PlayerConditionHandler.setSelectingRace(player, false);
            RaceManager.unloadPlayerRace(player);
            CustomSkinServerRegistry.removePlayer(player.getUUID());
        }
    }

    /**
     * Triggered after a player respawns from death.
     * Re-syncs the race to the client so camera height and visual scale update immediately.
     */
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            AbstractRace race = RaceManager.getRaceOfPlayer(serverPlayer);
            if (race != null) {
                serverPlayer.refreshDimensions();
                FRNetwork.sendToTrackingAndSelf(new SyncPlayerRaceS2CPacket(serverPlayer.getUUID(), race.getId()), serverPlayer);
                if (race.getFoodSystemModifier() != null) {
                    RegenReserveManager.syncToClient(serverPlayer, race.getFoodSystemModifier().getMaxReserve());
                }
            }
        }
    }

    /**
     * Triggered when a player moves between dimensions (e.g., Overworld to Nether).
     * Forces both server and client to recalculate the custom hitbox for the new dimension.
     */
    @SubscribeEvent
    public static void onPlayerChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            serverPlayer.refreshDimensions();
            AbstractRace race = RaceManager.getRaceOfPlayer(serverPlayer);
            if (race != null) {
                FRNetwork.sendToTrackingAndSelf(new SyncPlayerRaceS2CPacket(serverPlayer.getUUID(), race.getId()), serverPlayer);
                if (race.getFoodSystemModifier() != null) {
                    RegenReserveManager.syncToClient(serverPlayer, race.getFoodSystemModifier().getMaxReserve());
                }
            }
        }
    }

    /**
     * Triggered when a player dies or moves between dimensions.
     * Transfers race data and starter kit flags to the new player entity.
     */
    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        Player newPlayer = event.getEntity();

        String oldRaceId = original.getPersistentData().getString("finesse_race_id");
        if (!oldRaceId.isEmpty()) {
            newPlayer.getPersistentData().putString("finesse_race_id", oldRaceId);
        }

        boolean kitGiven = original.getPersistentData().getBoolean(StarterKitHandler.NBT_STARTER_KIT_GIVEN);
        newPlayer.getPersistentData().putBoolean(StarterKitHandler.NBT_STARTER_KIT_GIVEN, kitGiven);

        if (event.isWasDeath()) {
            newPlayer.getPersistentData().putFloat(RegenReserveManager.NBT_REGEN_RESERVE, 0.0F);
        } else {
            float oldReserve = original.getPersistentData().getFloat(RegenReserveManager.NBT_REGEN_RESERVE);
            newPlayer.getPersistentData().putFloat(RegenReserveManager.NBT_REGEN_RESERVE, oldReserve);
        }
        RegenReserveManager.unloadPlayerReserve(original);
        RegenReserveManager.loadPlayerReserve(newPlayer);

        RaceManager.unloadPlayerRace(original);
        RaceManager.loadPlayerRace(newPlayer);

        AbstractRace newRace = RaceManager.getRaceOfPlayer(newPlayer);
        if (newRace != null) {
            RaceAttributeManager.applyRaceAttributes(newPlayer, newRace);
            newPlayer.refreshDimensions();
        }
    }

    /**
     * Called every tick for every player (20 times per second).
     * Handles race passive abilities and prevents drowning/burning while selecting a race.
     */
    @SubscribeEvent
    @SuppressWarnings("resource")
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        // Execute logic only at the end of the tick on the logical server
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide()) {
            return;
        }

        Player player = event.player;
        AbstractRace currentRace = RaceManager.getRaceOfPlayer(player);

        if (currentRace == null || PlayerConditionHandler.isExplicitlySelecting(player)) {
            player.setAirSupply(player.getMaxAirSupply());
            if (player.isOnFire()) {
                player.clearFire();
            }
            return;
        }

        // Apply passive race abilities
        currentRace.onPlayerTick(player);
    }

    /**
     * Triggered when a player enters another player's tracking range in multiplayer.
     * Ensures the newly visible player renders with the correct race scale and hitbox.
     */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer tracker) {
            AbstractRace race = RaceManager.getRaceOfPlayer(target);
            String raceId = race != null ? race.getId() : "none";
            FRNetwork.sendToPlayer(new SyncPlayerRaceS2CPacket(target.getUUID(), raceId), tracker);
            CustomSkinServerRegistry.syncToTracker(target, tracker);
            StandingSleepManager.syncToTracker(target, tracker);
        }
    }

    /**
     * Triggered when data packs are reloaded (e.g., /reload command).
     */
    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(StarterKitManager.INSTANCE);
    }

    /**
     * Triggered when data packs are synchronized with clients.
     */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        var packet = new SyncStarterKitsS2CPacket(StarterKitManager.getAllKitsForSync());
        if (event.getPlayer() != null) {
            FRNetwork.sendToPlayer(packet, event.getPlayer());
        } else {
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                FRNetwork.sendToPlayer(packet, player);
            }
        }
    }

    /**
     * Registers custom server commands.
     */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        StarterKitCommand.register(event.getDispatcher());
    }

    /**
     * Cancels any incoming damage if the player is currently selecting a race.
     */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof Player player && PlayerConditionHandler.isSelectingRace(player)) {
            event.setCanceled(true);
        }
    }

    /**
     * Prevents the player from being knocked back by attacks or explosions while selecting a race.
     */
    @SubscribeEvent
    public static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof Player player && PlayerConditionHandler.isSelectingRace(player)) {
            event.setCanceled(true);
        }
    }

    /**
     * Prevents mobs from targeting the player while they are selecting a race.
     */
    @SubscribeEvent
    public static void onMobChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() instanceof Player player && PlayerConditionHandler.isSelectingRace(player)) {
            event.setCanceled(true);
        }
    }

    /**
     * Track player deaths (collecting data into a database).
     */
    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DamageSource source = event.getSource();
            String cause;

            // If the damage was dealt by an entity (a mob, another player, or a projectile)
            if (source.getEntity() != null) {
                cause = Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getKey(source.getEntity().getType())).toString();
            } else {
                // If it involves the environment (lava, falling, drowning, custom damage)
                cause = source.getMsgId();
            }

            TelemetryManager.sendEvent(player, "DEATH", cause);
        }
    }

    /**
     * Track key development milestones (advancements) to measure the rate of progression (collecting data into a database).
     */
    @SubscribeEvent
    public static void onAdvancementEarned(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            String advId = event.getAdvancement().getId().toString();

            if (advId.startsWith("minecraft:story/") || advId.startsWith("minecraft:nether/") || advId.startsWith("minecraft:end/")) {
                TelemetryManager.sendEvent(player, "ADVANCEMENT", advId);
            }
        }
    }
}