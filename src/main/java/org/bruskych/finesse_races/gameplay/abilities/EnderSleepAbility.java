package org.bruskych.finesse_races.gameplay.abilities;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import org.bruskych.finesse_races.gameplay.abilities.core.AbilityCategory;
import org.bruskych.finesse_races.gameplay.abilities.core.RaceAbility;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.ISleepModifier;

// TODO: Совместить с такими модами: SleepTight, UpgradeAquatic, BetterDays.

/**
 * Neutral Enderian ability that forbids sleeping in beds (and setting bed spawn points),
 * allows sleeping while standing anywhere in the Overworld, and deals armor-ignoring damage
 * after a brief delay if attempted in the Nether or End.
 */
public class EnderSleepAbility implements RaceAbility, ISleepModifier {

    public static final TagKey<Item> DISPLAY_ITEMS_TAG = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath("finesse_races", "abilities/ender_sleep")
    );

    private final boolean checkNearbyMonsters;
    private final int unsafeWakeTicks;
    private final float unsafeDamage;

    /**
     * Configures the standing sleep ability parameters.
     *
     * @param checkNearbyMonsters whether nearby monsters block standing sleep in the Overworld
     * @param unsafeWakeTicks     delay in ticks before waking up with damage in Nether/End (40 = 2s)
     * @param unsafeDamage        damage dealt upon unsafe wake-up (6.0F = 3 hearts)
     */
    public EnderSleepAbility(boolean checkNearbyMonsters, int unsafeWakeTicks, float unsafeDamage) {
        this.checkNearbyMonsters = checkNearbyMonsters;
        this.unsafeWakeTicks = unsafeWakeTicks;
        this.unsafeDamage = unsafeDamage;
    }

    /**
     * Disallows sleeping in vanilla/modded beds and sleeping bags.
     */
    @Override
    public boolean canSleepInBed() {
        return false;
    }

    /**
     * Enables bedless standing sleep via the inventory action button.
     */
    @Override
    public boolean canSleepStanding() {
        return true;
    }

    /**
     * Prevents beds from setting a respawn point (only Respawn Anchors work naturally).
     */
    @Override
    public boolean blocksBedSpawnPoint() {
        return true;
    }

    /**
     * Returns whether hostile mobs within 8 blocks prevent standing sleep.
     */
    @Override
    public boolean checksNearbyMonsters() {
        return this.checkNearbyMonsters;
    }

    /**
     * Returns the delay in ticks before abrupt wake-up in unsafe dimensions.
     */
    @Override
    public int getUnsafeDimensionWakeTicks() {
        return this.unsafeWakeTicks;
    }

    /**
     * Returns the damage amount applied on unsafe dimension wake-up.
     */
    @Override
    public float getUnsafeDimensionDamage() {
        return this.unsafeDamage;
    }

    /**
     * Returns the localized action bar message shown when bed use is denied.
     */
    @Override
    public Component getBedBlockedMessage() {
        return Component.translatable("message.finesse_races.enderian.cannot_sleep_in_bed");
    }

    /**
     * Returns the localized action bar message shown after waking up in the Nether/End.
     */
    @Override
    public Component getUnsafeDimensionWakeMessage() {
        return Component.translatable("message.finesse_races.enderian.unsafe_sleep_wake");
    }

    /**
     * Returns the localized ability title for the race selection screen.
     */
    @Override
    public Component getTitle() {
        return Component.translatable("ability.finesse_races.ender_sleep.title");
    }

    /**
     * Returns the localized ability description for the race selection screen.
     */
    @Override
    public Component getDescription() {
        return Component.translatable("ability.finesse_races.ender_sleep.desc");
    }

    /**
     * Categorizes this ability as neutral in the UI.
     */
    @Override
    public AbilityCategory getCategory() {
        return AbilityCategory.NEUTRAL;
    }

    /**
     * Returns the item tag displayed on the ability card.
     */
    @Override
    public TagKey<Item> getDisplayItemsTag() {
        return DISPLAY_ITEMS_TAG;
    }
}