package org.bruskych.finesse_races.gameplay.races.particles;

import net.minecraft.world.entity.player.Player;

/**
 * Functional predicate that decides whether a race particle emitter should be active
 * for a given player at the current tick.
 */
@FunctionalInterface
public interface IParticleCondition {

    // Default condition: always active regardless of player state
    IParticleCondition ALWAYS = player -> true;

    /**
     * Evaluates whether the particle emitter is allowed to spawn particles for this player.
     *
     * @param player the target player
     * @return {@code true} if particles may spawn, {@code false} otherwise
     */
    boolean test(Player player);
}