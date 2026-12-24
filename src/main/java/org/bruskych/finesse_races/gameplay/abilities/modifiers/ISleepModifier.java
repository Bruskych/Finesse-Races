package org.bruskych.finesse_races.gameplay.abilities.modifiers;

import net.minecraft.network.chat.Component;

/**
 * Micro-interface for race abilities that alter vanilla sleeping rules,
 * bed interactions, spawn point behavior, or enable standing sleep.
 */
public interface ISleepModifier {

    /**
     * Returns whether the race is allowed to sleep in beds or modded sleeping bags.
     */
    boolean canSleepInBed();

    /**
     * Returns whether the race can initiate standing sleep without a bed.
     */
    boolean canSleepStanding();

    /**
     * Returns whether setting a spawn point via beds should be blocked
     * (Respawn Anchors and forced commands remain allowed).
     */
    boolean blocksBedSpawnPoint();

    /**
     * Returns whether nearby monsters prevent standing sleep in safe dimensions.
     */
    boolean checksNearbyMonsters();

    /**
     * Returns how many ticks the player stays asleep in an unsafe dimension (Nether/End)
     * before being jolted awake with damage (e.g., 40 ticks = 2 seconds).
     */
    int getUnsafeDimensionWakeTicks();

    /**
     * Returns the armor-ignoring damage dealt upon waking up in an unsafe dimension
     * (e.g., 6.0F = 3 hearts).
     */
    float getUnsafeDimensionDamage();

    /**
     * Returns the action bar message shown when the player tries to use a bed.
     */
    Component getBedBlockedMessage();

    /**
     * Returns the action bar message shown when jolted awake in an unsafe dimension.
     */
    Component getUnsafeDimensionWakeMessage();
}