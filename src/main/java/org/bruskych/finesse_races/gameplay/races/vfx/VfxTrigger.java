package org.bruskych.finesse_races.gameplay.races.vfx;

/**
 * Enumerates gameplay events that can trigger race-specific visual effects.
 */
public enum VfxTrigger {

    // Triggered right before the player teleports (ender pearl, chorus fruit, /tp, etc.)
    ON_TELEPORT,

    // Triggered when the player receives damage
    ON_HURT
}