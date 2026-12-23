package org.bruskych.finesse_races.core.events;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.TriggerRaceVfxS2CPacket;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;
import org.bruskych.finesse_races.gameplay.races.vfx.IVfxEffectConfig;
import org.bruskych.finesse_races.gameplay.races.vfx.RaceVfxProfile;
import org.bruskych.finesse_races.gameplay.races.vfx.VfxTrigger;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side listener that detects gameplay triggers (teleports, damage) and broadcasts
 * lightweight VFX packets to the player and nearby tracking clients.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RaceVfxServerHandler {

    // Tracks last trigger game time per player and trigger type to enforce cooldowns
    private static final Map<UUID, Map<VfxTrigger, Long>> LAST_TRIGGER_TIME = new ConcurrentHashMap<>();

    /**
     * Prevents instantiation of this event subscriber.
     */
    private RaceVfxServerHandler() {
    }

    /**
     * Triggers teleport VFX at the player's origin position before the teleport moves them.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEntityTeleport(EntityTeleportEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        // Ignore micro-teleports smaller than 0.5 blocks
        double dx = event.getTargetX() - player.getX();
        double dy = event.getTargetY() - player.getY();
        double dz = event.getTargetZ() - player.getZ();
        if ((dx * dx + dy * dy + dz * dz) < 0.25D) {
            return;
        }

        dispatchTrigger(player, VfxTrigger.ON_TELEPORT);
    }

    /**
     * Triggers hurt VFX when the player takes non-zero damage.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            dispatchTrigger(player, VfxTrigger.ON_HURT);
        }
    }

    /**
     * Cleans up cooldown entries when a player logs out.
     */
    @SubscribeEvent
    public static void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_TRIGGER_TIME.remove(event.getEntity().getUUID());
    }

    /**
     * Clears all cooldown tracking data when the server stops.
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_TRIGGER_TIME.clear();
    }

    /**
     * Checks race VFX rules and cooldowns, then sends a VFX packet to tracking clients and the player.
     */
    private static void dispatchTrigger(ServerPlayer player, VfxTrigger trigger) {
        if (player.isSpectator() || player.isInvisible()) {
            return;
        }

        AbstractRace race = RaceManager.getRaceOfPlayer(player);
        if (race == null) {
            return;
        }

        RaceVfxProfile profile = race.getVfxProfile();
        List<IVfxEffectConfig> effects = profile.getEffects(trigger);
        if (effects.isEmpty()) {
            return;
        }

        // Enforce the minimum cooldown across effects bound to this trigger
        long now = player.level().getGameTime();
        int cooldown = effects.get(0).getCooldownTicks();
        if (cooldown > 0) {
            Map<VfxTrigger, Long> playerCooldowns = LAST_TRIGGER_TIME.computeIfAbsent(
                    player.getUUID(), k -> new EnumMap<>(VfxTrigger.class)
            );
            Long lastTime = playerCooldowns.get(trigger);
            if (lastTime != null && (now - lastTime) < cooldown) {
                return;
            }
            playerCooldowns.put(trigger, now);
        }

        TriggerRaceVfxS2CPacket packet = new TriggerRaceVfxS2CPacket(
                player.getUUID(), trigger,
                player.getX(), player.getY(), player.getZ(),
                player.yBodyRot, player.getYHeadRot(), player.getXRot()
        );
        FRNetwork.sendToTrackingAndSelf(packet, player);
    }
}