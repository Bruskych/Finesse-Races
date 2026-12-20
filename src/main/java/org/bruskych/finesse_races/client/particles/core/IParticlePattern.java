package org.bruskych.finesse_races.client.particles.core;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import org.bruskych.finesse_races.gameplay.races.particles.ParticleEmitterConfig;

/**
 * Client-side strategy interface defining the spawn geometry and motion math
 * for a specific {@code ParticlePatternType}.
 */
@FunctionalInterface
public interface IParticlePattern {

    /**
     * Spawns particles in the client world around the given player according to the config.
     *
     * @param level  the client level where particles are added
     * @param player the player emitting the particles
     * @param config the emitter parameters (particle type, count, radius, speed)
     * @param random random source used for position and velocity variation
     */
    void spawn(Level level, Player player, ParticleEmitterConfig config, RandomSource random);
}