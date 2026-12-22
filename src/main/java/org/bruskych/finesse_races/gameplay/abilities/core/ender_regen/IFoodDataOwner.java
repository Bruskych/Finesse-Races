package org.bruskych.finesse_races.gameplay.abilities.core.ender_regen;

import net.minecraft.world.entity.player.Player;

/**
 * Internal duck interface allowing {@code FoodDataMixin} to know which {@link Player} owns it.
 */
public interface IFoodDataOwner {

    /**
     * Binds this {@code FoodData} instance to its owning player.
     */
    void finesseRaces$setOwner(Player player);
}