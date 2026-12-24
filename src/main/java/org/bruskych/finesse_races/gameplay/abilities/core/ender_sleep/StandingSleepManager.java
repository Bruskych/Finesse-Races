package org.bruskych.finesse_races.gameplay.abilities.core.ender_sleep;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSetSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.SyncStandingSleepS2CPacket;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.ISleepModifier;
import org.bruskych.finesse_races.gameplay.conditions.PlayerConditionHandler;
import org.bruskych.finesse_races.gameplay.damage.FineDamageSources;
import org.bruskych.finesse_races.gameplay.damage.FineDamageTypes;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Standalone, zero-mixin manager for bed restrictions and bedless standing sleep.
 * Handles night-skipping (compatible with multiplayer {@code playersSleepingPercentage} and
 * Forge's {@code SleepFinishedTimeEvent}), phantom rest reset, damage wake-up, and Nether/End damage
 * without touching vanilla {@code Player#isSleeping()} or camera/pose logic.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StandingSleepManager {

    // Standard vanilla sleep duration before skipping the night (100 ticks = 5 seconds)
    private static final int NIGHT_SKIP_TICKS = 100;

    // Separate server and client sleep tracking (prevents thread races in singleplayer)
    private static final Map<UUID, SleepSession> SERVER_SESSIONS = new ConcurrentHashMap<>();
    private static final Set<UUID> CLIENT_SLEEPING = ConcurrentHashMap.newKeySet();

    /**
     * Tracks an active server-side standing sleep session.
     */
    private static final class SleepSession {
        int ticks;
        final boolean unsafeDimension;

        /**
         * Creates a new sleep session starting at tick 0.
         */
        SleepSession(boolean unsafeDimension) {
            this.ticks = 0;
            this.unsafeDimension = unsafeDimension;
        }
    }

    /**
     * Prevents instantiation of this static manager.
     */
    private StandingSleepManager() {
    }

    /**
     * Returns whether the given player is currently in bedless standing sleep on their active side.
     */
    public static boolean isStandingSleeping(Player player) {
        if (player == null) {
            return false;
        }
        boolean isClient = player.level() != null && player.level().isClientSide();
        return isClient
                ? CLIENT_SLEEPING.contains(player.getUUID())
                : SERVER_SESSIONS.containsKey(player.getUUID());
    }

    /**
     * Updates the client-side standing sleep cache from an incoming {@link SyncStandingSleepS2CPacket}.
     */
    public static void setClientSleeping(UUID playerUuid, boolean sleeping) {
        if (sleeping) {
            CLIENT_SLEEPING.add(playerUuid);
        } else {
            CLIENT_SLEEPING.remove(playerUuid);
        }
    }

    /**
     * Removes a single player from the client-side standing sleep cache.
     */
    public static void removeClientPlayer(UUID playerUuid) {
        CLIENT_SLEEPING.remove(playerUuid);
    }

    /**
     * Clears the client-side standing sleep cache on disconnect.
     */
    public static void clearClientState() {
        CLIENT_SLEEPING.clear();
    }

    /**
     * Attempts to start bedless standing sleep for the player when triggered from the inventory button.
     */
    public static void tryStartStandingSleep(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || SERVER_SESSIONS.containsKey(player.getUUID())) {
            return;
        }
        if (PlayerConditionHandler.isSelectingRace(player)) {
            return;
        }

        AbstractRace race = RaceManager.getRaceOfPlayer(player);
        if (race == null) {
            return;
        }
        ISleepModifier sleepMod = race.getSleepModifier();
        if (sleepMod == null || !sleepMod.canSleepStanding()) {
            return;
        }

        ServerLevel level = player.serverLevel();
        boolean isSafeDimension = level.dimensionType().bedWorks();

        if (isSafeDimension) {
            // Standard Overworld check: night or thunderstorm only
            if (level.isDay() && !level.isThundering()) {
                player.displayClientMessage(Component.translatable("block.minecraft.bed.no_sleep"), true);
                return;
            }

            // Optional vanilla-style 8x5x8 nearby monsters check
            if (sleepMod.checksNearbyMonsters() && !player.isCreative()) {
                Vec3 center = Vec3.atBottomCenterOf(player.blockPosition());
                List<Monster> monsters = level.getEntitiesOfClass(
                        Monster.class,
                        new AABB(
                                center.x() - 8.0D, center.y() - 5.0D, center.z() - 8.0D,
                                center.x() + 8.0D, center.y() + 5.0D, center.z() + 8.0D
                        ),
                        monster -> monster.isPreventingPlayerRest(player)
                );
                if (!monsters.isEmpty()) {
                    player.displayClientMessage(Component.translatable("block.minecraft.bed.not_safe"), true);
                    return;
                }
            }
        }

        SERVER_SESSIONS.put(player.getUUID(), new SleepSession(!isSafeDimension));
        FRNetwork.sendToTrackingAndSelf(new SyncStandingSleepS2CPacket(player.getUUID(), true), player);
    }

    /**
     * Ends standing sleep for the given server player and notifies all tracking clients.
     */
    public static void stopStandingSleep(ServerPlayer player) {
        if (SERVER_SESSIONS.remove(player.getUUID()) != null) {
            FRNetwork.sendToTrackingAndSelf(new SyncStandingSleepS2CPacket(player.getUUID(), false), player);
        }
    }

    /**
     * Syncs an active standing-sleep state to a player who just entered tracking range.
     */
    public static void syncToTracker(ServerPlayer target, ServerPlayer tracker) {
        if (SERVER_SESSIONS.containsKey(target.getUUID())) {
            FRNetwork.sendToPlayer(new SyncStandingSleepS2CPacket(target.getUUID(), true), tracker);
        }
    }

    /**
     * Advances active standing sleep sessions once per server tick, triggering night skip
     * in safe dimensions or wake-up damage after 2 seconds in the Nether/End.
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide()) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }

        SleepSession session = SERVER_SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }

        if (!player.isAlive() || player.isSpectator()) {
            stopStandingSleep(player);
            return;
        }

        session.ticks++;
        ServerLevel level = player.serverLevel();

        // Nether / End: jolt awake with armor-ignoring damage after configured ticks (40 = 2s)
        if (session.unsafeDimension) {
            AbstractRace race = RaceManager.getRaceOfPlayer(player);
            ISleepModifier sleepMod = (race != null) ? race.getSleepModifier() : null;
            int wakeTicks = (sleepMod != null) ? sleepMod.getUnsafeDimensionWakeTicks() : 40;

            if (session.ticks >= wakeTicks) {
                stopStandingSleep(player);
                if (sleepMod != null) {
                    player.hurt(
                            FineDamageSources.create(level, FineDamageTypes.ENDERIAN_UNSAFE_SLEEP),
                            sleepMod.getUnsafeDimensionDamage()
                    );
                    player.displayClientMessage(sleepMod.getUnsafeDimensionWakeMessage(), true);
                }
            }
            return;
        }

        // Overworld: wake up automatically if it is already daytime and clear
        if (level.isDay() && !level.isThundering()) {
            stopStandingSleep(player);
            return;
        }

        // After 5 seconds (100 ticks), check whether enough players are sleeping to skip the night
        if (session.ticks >= NIGHT_SKIP_TICKS) {
            trySkipNight(level);
        }
    }

    /**
     * Skips the night in the given dimension when the combined count of vanilla bed sleepers
     * and standing sleepers meets the {@code playersSleepingPercentage} gamerule.
     */
    private static void trySkipNight(ServerLevel level) {
        int requiredPercent = level.getGameRules().getInt(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE);
        if (requiredPercent > 100) {
            return;
        }

        int totalEligible = 0;
        int sleepingLongEnough = 0;

        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) {
                continue;
            }
            totalEligible++;
            SleepSession session = SERVER_SESSIONS.get(p.getUUID());
            boolean standingReady = session != null && !session.unsafeDimension && session.ticks >= NIGHT_SKIP_TICKS;
            if (p.isSleepingLongEnough() || standingReady) {
                sleepingLongEnough++;
            }
        }

        int needed = Math.max(1, (int) Math.ceil((totalEligible * requiredPercent) / 100.0D));
        if (sleepingLongEnough < needed) {
            return;
        }

        // Advance world time to morning and fire Forge's SleepFinishedTimeEvent for mod compatibility
        if (level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
            long nextMorning = level.getDayTime() + 24000L;
            nextMorning -= nextMorning % 24000L;
            long finalTime = ForgeEventFactory.onSleepFinished(level, nextMorning, level.getDayTime());
            level.setDayTime(finalTime);
        }

        // Clear rain/thunderstorm if weather cycle is enabled
        if (level.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE) && level.isRaining()) {
            level.setWeatherParameters(0, 0, false, false);
        }

        // Wake up both vanilla bed sleepers and standing sleepers, resetting phantom rest timers
        for (ServerPlayer p : level.players()) {
            if (p.isSleeping()) {
                p.stopSleepInBed(false, false);
            }
            if (SERVER_SESSIONS.containsKey(p.getUUID())) {
                p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
                stopStandingSleep(p);
            }
        }
    }

    /**
     * Immediately wakes up a standing-sleeping player if they receive any damage.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && SERVER_SESSIONS.containsKey(player.getUUID())) {
            stopStandingSleep(player);
        }
    }

    /**
     * Blocks right-clicking vanilla and modded beds before vanilla can set spawn or explode them.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        // Allow Shift + Right-Click with an item so the player can still place blocks against beds
        if (player.isSecondaryUseActive() && !event.getItemStack().isEmpty()) {
            return;
        }

        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof BedBlock) && !state.is(BlockTags.BEDS)) {
            return;
        }

        AbstractRace race = RaceManager.getRaceOfPlayer(player);
        if (race == null) {
            return;
        }
        ISleepModifier sleepMod = race.getSleepModifier();
        if (sleepMod == null || sleepMod.canSleepInBed()) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);

        if (!event.getLevel().isClientSide()) {
            player.displayClientMessage(sleepMod.getBedBlockedMessage(), true);
        }
    }

    /**
     * Blocks sleeping via modded sleeping bags, hammocks, or custom beds that call {@code startSleepInBed}.
     */
    @SubscribeEvent
    public static void onSleepInBed(PlayerSleepInBedEvent event) {
        Player player = event.getEntity();
        AbstractRace race = RaceManager.getRaceOfPlayer(player);
        if (race == null) {
            return;
        }
        ISleepModifier sleepMod = race.getSleepModifier();
        if (sleepMod == null || sleepMod.canSleepInBed()) {
            return;
        }

        event.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
        if (!player.level().isClientSide()) {
            player.displayClientMessage(sleepMod.getBedBlockedMessage(), true);
        }
    }

    /**
     * Prevents beds and modded sleep blocks from setting a respawn point,
     * while allowing Nether Respawn Anchors and forced {@code /spawnpoint} commands.
     */
    @SubscribeEvent
    public static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (event.isForced() || event.getNewSpawn() == null) {
            return;
        }

        Player player = event.getEntity();
        AbstractRace race = RaceManager.getRaceOfPlayer(player);
        if (race == null) {
            return;
        }
        ISleepModifier sleepMod = race.getSleepModifier();
        if (sleepMod == null || !sleepMod.blocksBedSpawnPoint()) {
            return;
        }

        // Whitelist Respawn Anchors; block all other natural spawn-setting blocks (beds, etc.)
        BlockPos spawnPos = event.getNewSpawn();
        BlockState state = player.level().getBlockState(spawnPos);
        if (!(state.getBlock() instanceof RespawnAnchorBlock)) {
            event.setCanceled(true);
        }
    }

    /**
     * Cleans up any active standing sleep session when a player logs out.
     */
    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SERVER_SESSIONS.remove(event.getEntity().getUUID());
    }

    /**
     * Clears all active standing sleep sessions when the server stops.
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SERVER_SESSIONS.clear();
    }
}