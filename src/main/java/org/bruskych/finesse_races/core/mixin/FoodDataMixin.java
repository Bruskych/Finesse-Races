package org.bruskych.finesse_races.core.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_regen.IFoodDataOwner;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_regen.RegenReserveManager;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.IFoodSystemModifier;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts {@link FoodData#eat(int, float)} so all food sources (items, cakes, modded food blocks)
 * refill the regeneration reserve for races that replace vanilla hunger.
 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin implements IFoodDataOwner {

    @Unique
    private Player finesseRaces$owner;

    /**
     * Stores the owning player reference when the player entity is constructed.
     */
    @Override
    public void finesseRaces$setOwner(Player player) {
        this.finesseRaces$owner = player;
    }

    /**
     * Redirects eaten food saturation into the player's regeneration reserve instead of vanilla hunger.
     */
    @Inject(method = "eat(IF)V", at = @At("HEAD"), cancellable = true)
    private void finesseRaces$onEat(int foodLevelModifier, float saturationLevelModifier, CallbackInfo ci) {
        Player player = this.finesseRaces$owner;
        if (player == null || player.level().isClientSide()) {
            return;
        }

        AbstractRace race = RaceManager.getRaceOfPlayer(player);
        if (race == null) {
            return;
        }

        IFoodSystemModifier foodMod = race.getFoodSystemModifier();
        if (foodMod == null || !foodMod.replacesHungerWithRegen()) {
            return;
        }

        // Ignore per-tick Saturation effect spam (handled as a cost-saving bonus in EnderRegenAbility)
        MobEffectInstance satEffect = player.getEffect(MobEffects.SATURATION);
        if (satEffect != null && saturationLevelModifier == 1.0F && foodLevelModifier == satEffect.getAmplifier() + 1) {
            ci.cancel();
            return;
        }

        // Convert vanilla saturation value (nutrition * saturationMod * 2) into regeneration reserve
        float saturationGain = foodLevelModifier * saturationLevelModifier * 2.0F * foodMod.getFoodGainMultiplier();
        if (saturationGain > 0.0F) {
            RegenReserveManager.addReserve(player, saturationGain, foodMod.getMaxReserve());
        }
        ci.cancel();
    }
}