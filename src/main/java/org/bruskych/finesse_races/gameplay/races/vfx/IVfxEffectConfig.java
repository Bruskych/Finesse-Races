package org.bruskych.finesse_races.gameplay.races.vfx;

/**
 * Base contract for all declarative race visual effect configurations.
 */
public interface IVfxEffectConfig {

    /**
     * Returns the minimum tick cooldown between consecutive triggers of this effect.
     */
    int getCooldownTicks();
}