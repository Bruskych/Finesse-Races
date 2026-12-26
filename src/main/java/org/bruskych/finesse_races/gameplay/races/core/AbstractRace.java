package org.bruskych.finesse_races.gameplay.races.core;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.bruskych.finesse_races.gameplay.abilities.core.RaceAbility;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.*;
import org.bruskych.finesse_races.gameplay.core.RaceFeature;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerAppearanceProfile;
import org.bruskych.finesse_races.gameplay.races.appearance.SeatedDimensionsCalculator;
import org.bruskych.finesse_races.gameplay.races.particles.RaceParticleProfile;
import org.bruskych.finesse_races.gameplay.races.vfx.RaceVfxProfile;
import org.bruskych.finesse_races.gameplay.starter.RaceStarterKit;
import org.bruskych.finesse_races.gameplay.traits.core.RaceTrait;
import org.bruskych.finesse_races.gameplay.traits.modifiers.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Abstract base class for all races.
 * Caches race abilities and traits by micro-interface at startup for O(1) runtime dispatch,
 * and exposes hitbox, visual appearance, particle, and starter kit profiles.
 */
public abstract class AbstractRace {

    // =========================================================================
    // --- DISPLAY, GUI & STARTER KIT FIELDS ---
    // =========================================================================

    private int displayOrder;
    private int difficulty;
    private final int plateU;
    private final int plateV;

    private RaceStarterKit starterKit = RaceStarterKit.EMPTY;

    // =========================================================================
    // --- EVENT LISTENERS & PROFILE CACHES ---
    // =========================================================================

    // Abilities and traits grouped by interface for O(1) lookup during gameplay
    private final List<IHurtModifier> hurtModifiers = new ArrayList<>();
    private final List<IItemUseModifier> itemUseModifiers = new ArrayList<>();
    private final List<IPotionSplashModifier> potionSplashModifiers = new ArrayList<>();
    private final List<IEnderAngerModifier> enderAngerModifiers = new ArrayList<>();
    private final List<ITickModifier> tickModifiers = new ArrayList<>();
    private final List<IAttackModifier> attackModifiers = new ArrayList<>();
    private final List<ILavaVisionModifier> lavaVisionModifiers = new ArrayList<>();
    private final List<IEnderPearlModifier> enderPearlModifiers = new ArrayList<>();
    private final List<IStepHeightModifier> stepHeightModifiers = new ArrayList<>();
    private final List<IBlockReachModifier> blockReachModifiers = new ArrayList<>();
    private final List<IEntityReachModifier> entityReachModifiers = new ArrayList<>();
    private final List<IMovementSpeedModifier> movementSpeedModifiers = new ArrayList<>();
    private final List<ISwimSpeedModifier> swimSpeedModifiers = new ArrayList<>();
    private final List<IAttackDamageModifier> attackDamageModifiers = new ArrayList<>();
    private final List<IMiningSpeedModifier> miningSpeedModifiers = new ArrayList<>();
    private final List<IAttackSpeedModifier> attackSpeedModifiers = new ArrayList<>();

    // Single-instance cached modifiers and precomputed hitbox profiles
    private IFoodSystemModifier foodSystemModifier = null;
    private ISleepModifier sleepModifier = null;
    private PlayerDimensionsProfile dimensionsProfile = PlayerDimensionsProfile.EMPTY;
    private EntityDimensions seatedDimensions = EntityDimensions.scalable(0.6F, 1.8F);
    private float seatedEyeHeight = 1.62F;

    // =========================================================================
    // --- CONSTRUCTOR ---
    // =========================================================================

    /**
     * Creates a race definition with its menu metadata and nameplate texture coordinates.
     *
     * @param defaultDisplayOrder list position in the race selection screen
     * @param defaultDifficulty   race difficulty rating from 1 to 3
     * @param plateU              X-coordinate on the GUI texture for the race's nameplate
     * @param plateV              Y-coordinate on the GUI texture for the race's nameplate
     */
    public AbstractRace(int defaultDisplayOrder, int defaultDifficulty, int plateU, int plateV) {
        this.displayOrder = defaultDisplayOrder;
        this.difficulty = defaultDifficulty;
        this.plateU = plateU;
        this.plateV = plateV;
    }

    // =========================================================================
    // --- FEATURE CACHE INITIALIZATION ---
    // =========================================================================

    /**
     * Scans all abilities and traits of this race once at registration time,
     * categorizing them by micro-interface and precomputing seated hitbox dimensions.
     */
    public void cacheAbilityListeners() {
        this.hurtModifiers.clear();
        this.itemUseModifiers.clear();
        this.potionSplashModifiers.clear();
        this.enderAngerModifiers.clear();
        this.tickModifiers.clear();
        this.attackModifiers.clear();
        this.lavaVisionModifiers.clear();
        this.enderPearlModifiers.clear();
        this.stepHeightModifiers.clear();
        this.blockReachModifiers.clear();
        this.entityReachModifiers.clear();
        this.movementSpeedModifiers.clear();
        this.swimSpeedModifiers.clear();
        this.attackDamageModifiers.clear();
        this.miningSpeedModifiers.clear();
        this.attackSpeedModifiers.clear();

        this.foodSystemModifier = null;
        this.sleepModifier = null;
        this.dimensionsProfile = PlayerDimensionsProfile.EMPTY;
        boolean hasSizeModifier = false;

        List<RaceFeature> allFeatures = new ArrayList<>();
        allFeatures.addAll(getAbilities());
        allFeatures.addAll(getTraits());

        for (RaceFeature feature : allFeatures) {
            if (feature instanceof IFoodSystemModifier fsm) this.foodSystemModifier = fsm;
            if (feature instanceof ISleepModifier sm) this.sleepModifier = sm;

            if (feature instanceof IHurtModifier hm) this.hurtModifiers.add(hm);
            if (feature instanceof IItemUseModifier ium) this.itemUseModifiers.add(ium);
            if (feature instanceof IPotionSplashModifier psm) this.potionSplashModifiers.add(psm);
            if (feature instanceof IEnderAngerModifier eam) this.enderAngerModifiers.add(eam);
            if (feature instanceof ITickModifier tm) this.tickModifiers.add(tm);
            if (feature instanceof IAttackModifier am) this.attackModifiers.add(am);
            if (feature instanceof ILavaVisionModifier lvm) this.lavaVisionModifiers.add(lvm);
            if (feature instanceof IEnderPearlModifier epm) this.enderPearlModifiers.add(epm);
            if (feature instanceof IStepHeightModifier shm) this.stepHeightModifiers.add(shm);
            if (feature instanceof IBlockReachModifier brm) this.blockReachModifiers.add(brm);
            if (feature instanceof IEntityReachModifier erm) this.entityReachModifiers.add(erm);
            if (feature instanceof IMovementSpeedModifier msm) this.movementSpeedModifiers.add(msm);
            if (feature instanceof ISwimSpeedModifier ssm) this.swimSpeedModifiers.add(ssm);
            if (feature instanceof IAttackDamageModifier adm) this.attackDamageModifiers.add(adm);
            if (feature instanceof IMiningSpeedModifier msm) this.miningSpeedModifiers.add(msm);
            if (feature instanceof IAttackSpeedModifier asm) this.attackSpeedModifiers.add(asm);

            if (feature instanceof IEntitySizeModifier sizeModifier) {
                if (hasSizeModifier) {
                    throw new IllegalStateException("Race '" + getId() + "' defines multiple IEntitySizeModifier instances.");
                }
                PlayerDimensionsProfile profile = sizeModifier.getDimensionsProfile();
                this.dimensionsProfile = profile != null ? profile : PlayerDimensionsProfile.EMPTY;
                hasSizeModifier = true;
            }
        }

        // Precompute seated dimensions and camera height once to avoid per-call allocations
        EntityDimensions standingCustom = this.dimensionsProfile.getDimensions(Pose.STANDING);
        float standingWidth = (standingCustom != null) ? standingCustom.width : 0.6F;
        PlayerAppearanceProfile appearance = getAppearanceProfile();
        this.seatedDimensions = SeatedDimensionsCalculator.computeSeatedDimensions(appearance, standingWidth);
        this.seatedEyeHeight = SeatedDimensionsCalculator.computeSeatedEyeHeight(appearance, this.seatedDimensions);
    }

    /**
     * Retrieves a cached modifier list by its micro-interface class in O(1) time.
     *
     * @param type the micro-interface class (e.g., {@code IStepHeightModifier.class})
     * @param <T>  the modifier type
     * @return the cached list of matching modifiers, or an empty list
     */
    @SuppressWarnings("unchecked")
    public <T> List<T> getModifiersOf(Class<T> type) {
        if (type == IStepHeightModifier.class) return (List<T>) this.stepHeightModifiers;
        if (type == IHurtModifier.class) return (List<T>) this.hurtModifiers;
        if (type == IItemUseModifier.class) return (List<T>) this.itemUseModifiers;
        if (type == IPotionSplashModifier.class) return (List<T>) this.potionSplashModifiers;
        if (type == IEnderAngerModifier.class) return (List<T>) this.enderAngerModifiers;
        if (type == ITickModifier.class) return (List<T>) this.tickModifiers;
        if (type == IAttackModifier.class) return (List<T>) this.attackModifiers;
        if (type == ILavaVisionModifier.class) return (List<T>) this.lavaVisionModifiers;
        if (type == IEnderPearlModifier.class) return (List<T>) this.enderPearlModifiers;
        if (type == IBlockReachModifier.class) return (List<T>) this.blockReachModifiers;
        if (type == IEntityReachModifier.class) return (List<T>) this.entityReachModifiers;
        if (type == IMovementSpeedModifier.class) return (List<T>) this.movementSpeedModifiers;
        if (type == ISwimSpeedModifier.class) return (List<T>) this.swimSpeedModifiers;
        if (type == IAttackDamageModifier.class) return (List<T>) this.attackDamageModifiers;
        if (type == IMiningSpeedModifier.class) return (List<T>) this.miningSpeedModifiers;
        if (type == IAttackSpeedModifier.class) return (List<T>) this.attackSpeedModifiers;

        return Collections.emptyList();
    }

    // =========================================================================
    // --- FAST MODIFIER GETTERS (O(1)) ---
    // =========================================================================

    // Instant access to cached ability lists for Forge event handlers
    public List<IHurtModifier> getHurtModifiers() { return this.hurtModifiers; }
    public List<IItemUseModifier> getItemUseModifiers() { return this.itemUseModifiers; }
    public List<IPotionSplashModifier> getPotionSplashModifiers() { return this.potionSplashModifiers; }
    public List<IEnderAngerModifier> getEnderAngerModifiers() { return this.enderAngerModifiers; }
    public List<IAttackModifier> getAttackModifiers() { return this.attackModifiers; }
    public List<ILavaVisionModifier> getLavaVisionModifiers() { return this.lavaVisionModifiers; }
    public List<IEnderPearlModifier> getEnderPearlModifiers() { return this.enderPearlModifiers; }

    // Custom food/regeneration modifier (null if the race uses vanilla hunger)
    public IFoodSystemModifier getFoodSystemModifier() { return this.foodSystemModifier; }

    // Custom sleep rules modifier (null if the race uses vanilla bed sleep)
    public ISleepModifier getSleepModifier() { return this.sleepModifier; }

    // =========================================================================
    // --- DIMENSIONS, APPEARANCE & PARTICLE PROFILES ---
    // =========================================================================

    // Precomputed hitbox and eye height profile for this race
    public PlayerDimensionsProfile getDimensionsProfile() { return this.dimensionsProfile; }

    // Precomputed hitbox and camera height while seated in a vehicle or mount
    public EntityDimensions getSeatedDimensions() { return this.seatedDimensions; }
    public float getSeatedEyeHeight() { return this.seatedEyeHeight; }

    /**
     * Computes hitbox dimensions for the given pose and head pitch angle (in radians).
     * Override in races whose hitbox dynamically changes with head tilt (e.g., Demon horns).
     */
    public EntityDimensions getDynamicDimensions(Pose pose, boolean seated, float headPitchRadians) {
        if (seated) {
            return this.seatedDimensions;
        }
        EntityDimensions custom = this.dimensionsProfile.getDimensions(pose);
        if (custom != null) {
            return custom;
        }
        return switch (pose) {
            case CROUCHING -> EntityDimensions.scalable(0.6F, 1.5F);
            case SWIMMING, FALL_FLYING, SPIN_ATTACK -> EntityDimensions.scalable(0.6F, 0.6F);
            case SLEEPING, DYING -> EntityDimensions.fixed(0.2F, 0.2F);
            default -> EntityDimensions.scalable(0.6F, 1.8F);
        };
    }

    // Visual appearance profile (custom limb geometry, textures, and armor fitting)
    public PlayerAppearanceProfile getAppearanceProfile() { return PlayerAppearanceProfile.EMPTY; }

    // Ambient particle profile (defaults to no particles)
    public RaceParticleProfile getParticleProfile() { return RaceParticleProfile.EMPTY; }

    // Event-driven visual effects profile (afterimages, camera shake, etc.)
    public RaceVfxProfile getVfxProfile() { return RaceVfxProfile.EMPTY; }

    // =========================================================================
    // --- DISPLAY & GUI SETTINGS ---
    // =========================================================================

    // Nameplate texture coordinates (U, V) on the GUI sheet
    public int getPlateU() { return this.plateU; }
    public int getPlateV() { return this.plateV; }

    // Display order in the race selection menu
    public int getDisplayOrder() { return this.displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }

    // Race difficulty rating (1-3)
    public int getDifficulty() { return this.difficulty; }
    public void setDifficulty(int difficulty) { this.difficulty = difficulty; }

    // =========================================================================
    // --- STARTER KIT ACCESSORS ---
    // =========================================================================

    // Full starter kit assigned to this race
    public RaceStarterKit getStarterKit() { return this.starterKit; }
    public void setStarterKit(RaceStarterKit starterKit) {
        this.starterKit = starterKit != null ? starterKit : RaceStarterKit.EMPTY;
    }

    // Starter hotbar and offhand item getters
    public List<ItemStack> getStarterHotbar() { return this.starterKit.getHotbarItems(); }
    public ItemStack getStarterHotbarItem(int slot) { return this.starterKit.getHotbarItem(slot); }
    public ItemStack getStarterOffhandItem() { return this.starterKit.getOffhandItem(); }

    // Sets a hotbar slot item (0-8), initializing the starter kit if empty
    public void setStarterHotbarItem(int slot, ItemStack stack) {
        if (this.starterKit == RaceStarterKit.EMPTY) {
            this.starterKit = new RaceStarterKit();
        }
        this.starterKit.setHotbarItem(slot, stack != null ? stack : ItemStack.EMPTY);
    }

    // Sets the offhand item, initializing the starter kit if empty
    public void setStarterOffhandItem(ItemStack stack) {
        if (this.starterKit == RaceStarterKit.EMPTY) {
            this.starterKit = new RaceStarterKit();
        }
        this.starterKit.setOffhandItem(stack != null ? stack : ItemStack.EMPTY);
    }

    // =========================================================================
    // --- RUNTIME TICK LOGIC ---
    // =========================================================================

    /**
     * Executes all cached passive tick modifiers for the player (called once per server tick).
     */
    public void onPlayerTick(Player player) {
        if (!this.tickModifiers.isEmpty()) {
            for (ITickModifier modifier : this.tickModifiers) {
                modifier.onTick(player);
            }
        }
    }

    // =========================================================================
    // --- ABSTRACT RACE DEFINITIONS ---
    // =========================================================================

    // Technical identifier for the race (e.g., "enderian")
    public abstract String getId();

    // Display name and lore shown in the RaceSelectionScreen
    public abstract Component getDisplayName();
    public abstract Component getDisplayStory();

    // Lists of abilities and passive attribute traits belonging to this race
    public abstract List<RaceAbility> getAbilities();
    public abstract List<RaceTrait> getTraits();
}