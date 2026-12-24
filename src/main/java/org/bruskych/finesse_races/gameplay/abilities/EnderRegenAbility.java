package org.bruskych.finesse_races.gameplay.abilities;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameRules;

import org.bruskych.finesse_races.gameplay.abilities.core.AbilityCategory;
import org.bruskych.finesse_races.gameplay.abilities.core.RaceAbility;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_regen.RegenReserveManager;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.IFoodSystemModifier;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.ITickModifier;

// TODO: Совместить с такими модами: Farmers_Delight, Apple_Skin, Dungeons_Delight.

/**
 * Replaces vanilla hunger with a regeneration reserve bar for the Enderian race.
 * Eating food refills the reserve; missing health drains it at vanilla speed,
 * while Hunger and Saturation effects modify drain efficiency.
 */
public class EnderRegenAbility implements RaceAbility, IFoodSystemModifier, ITickModifier {

    public static final TagKey<Item> DISPLAY_ITEMS_TAG = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath("finesse_races", "abilities/ender_regen")
    );

    private final float maxReserve;
    private final float foodGainMultiplier;
    private final int healIntervalTicks;
    private final float healAmount;
    private final float reserveCostPerHeal;
    private final float idleDecayPerSecond;

    /**
     * Configures all balance parameters for the regeneration reserve system.
     *
     * @param maxReserve         maximum bar capacity (20.0 = 10 full icons)
     * @param foodGainMultiplier multiplier applied to food saturation (1.0 = vanilla saturation)
     * @param healIntervalTicks  ticks between heals (10 = 1 full heart/sec like vanilla saturation)
     * @param healAmount         HP restored per heal tick (1.0 = half a heart)
     * @param reserveCostPerHeal reserve drained per heal tick (1.25 ≈ 5 full hearts per steak)
     * @param idleDecayPerSecond reserve drained per second at full HP (0.2 = 1 full cell per 10s)
     */
    public EnderRegenAbility(
            float maxReserve,
            float foodGainMultiplier,
            int healIntervalTicks,
            float healAmount,
            float reserveCostPerHeal,
            float idleDecayPerSecond
    ) {
        this.maxReserve = maxReserve;
        this.foodGainMultiplier = foodGainMultiplier;
        this.healIntervalTicks = Math.max(1, healIntervalTicks);
        this.healAmount = healAmount;
        this.reserveCostPerHeal = reserveCostPerHeal;
        this.idleDecayPerSecond = Math.max(0.0F, idleDecayPerSecond);
    }

    /**
     * Keeps vanilla hunger locked at a safe non-regenerating level, processes natural healing,
     * and applies slow passive decay with mirrored Hunger/Saturation effect modifiers.
     */
    @Override
    public void onTick(Player player) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return;
        }

        float reserve = RegenReserveManager.getReserve(player);

        // 17 allows sprinting & eating without vanilla regen; 20 prevents wasting food when full
        FoodData foodData = player.getFoodData();
        foodData.setFoodLevel(reserve >= this.maxReserve ? 20 : 17);
        foodData.setSaturation(0.0F);
        foodData.setExhaustion(0.0F);

        if (reserve <= 0.0F) {
            return;
        }

        MobEffectInstance hungerEffect = player.getEffect(MobEffects.HUNGER);
        MobEffectInstance saturationEffect = player.getEffect(MobEffects.SATURATION);

        // 1. Natural regeneration when missing health (pauses passive decay to prevent double drain)
        if (player.isHurt()) {
            boolean canNaturalRegen = player.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
            if (canNaturalRegen && player.tickCount % this.healIntervalTicks == 0) {
                player.heal(this.healAmount);

                // Saturation effect: higher level increases chance to skip spending reserve on heal
                if (saturationEffect != null) {
                    float saveChance = Math.min(0.8F, 0.35F + 0.15F * saturationEffect.getAmplifier());
                    if (player.getRandom().nextFloat() < saveChance) {
                        return;
                    }
                }

                float cost = this.reserveCostPerHeal;

                // Hunger effect: higher level increases chance to drain an extra 0.5 cell (1.0F)
                if (hungerEffect != null) {
                    float penaltyChance = Math.min(0.8F, 0.35F + 0.15F * hungerEffect.getAmplifier());
                    if (player.getRandom().nextFloat() < penaltyChance) {
                        cost += 1.0F;
                    }
                }

                RegenReserveManager.addReserve(player, -cost, this.maxReserve);
            }
            return;
        }

        // 2. Slow passive decay ONLY at full health (checked once per second)
        if (this.idleDecayPerSecond > 0.0F && player.tickCount % 20 == 0) {
            float decay = this.idleDecayPerSecond;

            // Hunger accelerates idle decay (2x, 3x...), while Saturation slows it down (1/2x, 1/3x...)
            if (hungerEffect != null) {
                decay *= (hungerEffect.getAmplifier() + 2);
            }
            if (saturationEffect != null) {
                decay /= (saturationEffect.getAmplifier() + 2);
            }

            RegenReserveManager.addReserve(player, -decay, this.maxReserve);
        }
    }

    @Override
    public boolean replacesHungerWithRegen() { return true; }

    @Override
    public float getMaxReserve() { return this.maxReserve; }

    @Override
    public float getFoodGainMultiplier() { return this.foodGainMultiplier; }

    @Override
    public int getHealIntervalTicks() { return this.healIntervalTicks; }

    @Override
    public float getHealAmount() { return this.healAmount; }

    @Override
    public float getReserveCostPerHeal() { return this.reserveCostPerHeal; }

    @Override
    public float getIdleDecayPerSecond() { return this.idleDecayPerSecond; }

    @Override
    public Component getTitle() {
        return Component.translatable("ability.finesse_races.ender_regen.title");
    }

    @Override
    public Component getDescription() {
        return Component.translatable("ability.finesse_races.ender_regen.desc");
    }

    @Override
    public AbilityCategory getCategory() {
        return AbilityCategory.BENEFICIAL;
    }

    @Override
    public TagKey<Item> getDisplayItemsTag() {
        return DISPLAY_ITEMS_TAG;
    }
}