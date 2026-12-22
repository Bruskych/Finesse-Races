package org.bruskych.finesse_races.gameplay.abilities.modifiers;

/**
 * Micro-interface for abilities that replace vanilla hunger with a custom regeneration reserve bar.
 */
public interface IFoodSystemModifier {

    /**
     * Returns {@code true} if vanilla hunger is replaced by the regeneration reserve system.
     */
    boolean replacesHungerWithRegen();

    /**
     * Returns the maximum capacity of the regeneration reserve bar (20.0 = 10 full icons).
     */
    float getMaxReserve();

    /**
     * Returns the multiplier applied to vanilla food saturation when refilling the reserve.
     */
    float getFoodGainMultiplier();

    /**
     * Returns the tick interval between natural healing ticks (vanilla fast regen = 10 ticks).
     */
    int getHealIntervalTicks();

    /**
     * Returns how much health (in HP) is restored per healing tick (1.0 = half a heart).
     */
    float getHealAmount();

    /**
     * Returns how many reserve points are consumed to restore one healing tick.
     */
    float getReserveCostPerHeal();

    /**
     * Returns how many reserve points passively decay per second when at full health.
     */
    float getIdleDecayPerSecond();
}