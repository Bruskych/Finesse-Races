package org.bruskych.finesse_races.client.particles.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.conditions.PlayerConditionHandler;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;
import org.bruskych.finesse_races.gameplay.races.particles.ParticleEmitterConfig;
import org.bruskych.finesse_races.gameplay.races.particles.RaceParticleProfile;

import java.util.List;

/**
 * Client-side Forge event handler that ticks ambient race particles for all visible players.
 * Runs exclusively on {@link Dist#CLIENT} with distance culling and vanilla particle-setting support
 * to ensure zero server TPS impact and minimal FPS overhead.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RaceParticleClientHandler {

    // Skip spawning ambient particles for remote players further than 32 blocks away
    private static final double MAX_RENDER_DISTANCE_SQR = 32.0D * 32.0D;

    /**
     * Prevents instantiation of this event listener class.
     */
    private RaceParticleClientHandler() {
    }

    /**
     * Processes ambient race particle emitters once per client tick for all loaded players.
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.level == null || mc.player == null) {
            return;
        }

        // Respect vanilla Video Settings -> Particles (ALL / DECREASED / MINIMAL)
        ParticleStatus particleStatus = mc.options.particles().get();
        if (particleStatus == ParticleStatus.MINIMAL) {
            return;
        }
        int intervalMultiplier = (particleStatus == ParticleStatus.DECREASED) ? 2 : 1;
        boolean isFirstPerson = mc.options.getCameraType().isFirstPerson();

        for (Player player : mc.level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.isInvisible()) {
                continue;
            }
            if (PlayerConditionHandler.isExplicitlySelecting(player)) {
                continue;
            }

            // Distance culling using squared distance to avoid expensive Math.sqrt calls
            boolean isLocalPlayer = (player == mc.player);
            if (!isLocalPlayer && player.distanceToSqr(mc.player) > MAX_RENDER_DISTANCE_SQR) {
                continue;
            }

            AbstractRace race = RaceManager.getRaceOfPlayer(player);
            if (race == null) {
                continue;
            }

            RaceParticleProfile profile = race.getParticleProfile();
            if (profile.isEmpty()) {
                continue;
            }

            tickEmitters(mc, player, profile.getEmitters(), isLocalPlayer, isFirstPerson, intervalMultiplier);
        }
    }

    /**
     * Iterates through a player's configured emitters and triggers matching patterns.
     */
    private static void tickEmitters(
            Minecraft mc,
            Player player,
            List<ParticleEmitterConfig> emitters,
            boolean isLocalPlayer,
            boolean isFirstPerson,
            int intervalMultiplier
    ) {
        // Indexed loop avoids Iterator allocations on every client tick
        for (int i = 0; i < emitters.size(); i++) {
            ParticleEmitterConfig config = emitters.get(i);

            // Prevent particles from obstructing the local player's first-person view
            if (isLocalPlayer && isFirstPerson && config.shouldHideInFirstPerson()) {
                continue;
            }

            // Offset by entity ID so multiple players do not spawn particles on the exact same tick
            int interval = config.getIntervalTicks() * intervalMultiplier;
            if ((player.tickCount + player.getId()) % interval != 0) {
                continue;
            }

            if (config.getChance() < 1.0F && player.getRandom().nextFloat() > config.getChance()) {
                continue;
            }

            if (!config.getCondition().test(player)) {
                continue;
            }

            IParticlePattern pattern = ParticlePatternRegistry.get(config.getPatternType());
            if (pattern != null) {
                pattern.spawn(mc.level, player, config, player.getRandom());
            }
        }
    }
}