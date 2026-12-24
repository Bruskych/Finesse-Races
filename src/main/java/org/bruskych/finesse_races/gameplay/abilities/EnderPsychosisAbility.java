package org.bruskych.finesse_races.gameplay.abilities;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import org.bruskych.finesse_races.gameplay.abilities.core.AbilityCategory;
import org.bruskych.finesse_races.gameplay.abilities.core.RaceAbility;
import org.bruskych.finesse_races.gameplay.abilities.core.psychosis.PsychosisManager;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.ITickModifier;

// TODO: Совместить с такими модами:

/**
 * Neutral Enderian ability ("Psychosis"): mutual eye contact with any non-Ender living entity
 * within 32 blocks builds up camera/head shaking and first-person static noise, causing involuntary
 * melee attacks — or teleporting directly in front of a distant observer once intensity peaks.
 */
public class EnderPsychosisAbility implements RaceAbility, ITickModifier {

    public static final TagKey<Item> DISPLAY_ITEMS_TAG = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath("finesse_races", "abilities/ender_psychosis")
    );

    private final double maxDistance;
    private final float buildupPerTick;
    private final float decayPerTick;
    private final float attackThreshold;

    /**
     * Configures the psychosis eye-contact mechanics.
     *
     * @param maxDistance     maximum eye-contact detection distance in blocks (e.g., 32.0)
     * @param buildupPerTick  intensity gain per tick during eye contact (0.025F = ~2s to peak)
     * @param decayPerTick    intensity loss per tick after breaking eye contact (0.06F = ~0.8s)
     * @param attackThreshold minimum intensity [0..1] before involuntary melee attacks begin
     */
    public EnderPsychosisAbility(
            double maxDistance,
            float buildupPerTick,
            float decayPerTick,
            float attackThreshold
    ) {
        this.maxDistance = maxDistance;
        this.buildupPerTick = buildupPerTick;
        this.decayPerTick = decayPerTick;
        this.attackThreshold = attackThreshold;
    }

    /**
     * Evaluates mutual eye contact and updates psychosis intensity once per server tick.
     */
    @Override
    public void onTick(Player player) {
        PsychosisManager.tickPlayer(
                player,
                this.maxDistance,
                this.buildupPerTick,
                this.decayPerTick,
                this.attackThreshold
        );
    }

    /**
     * Returns the localized ability title for the race selection screen.
     */
    @Override
    public Component getTitle() {
        return Component.translatable("ability.finesse_races.ender_psychosis.title");
    }

    /**
     * Returns the localized ability description for the race selection screen.
     */
    @Override
    public Component getDescription() {
        return Component.translatable("ability.finesse_races.ender_psychosis.desc");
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