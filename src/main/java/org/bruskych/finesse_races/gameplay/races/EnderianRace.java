package org.bruskych.finesse_races.gameplay.races;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;

import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.core.init.FineParticles;
import org.bruskych.finesse_races.gameplay.abilities.*;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerAppearanceProfile;
import org.bruskych.finesse_races.gameplay.races.core.PlayerDimensionsProfile;
import org.bruskych.finesse_races.gameplay.abilities.core.RaceAbility;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.particles.ParticleEmitterConfig;
import org.bruskych.finesse_races.gameplay.races.particles.ParticlePatternType;
import org.bruskych.finesse_races.gameplay.races.particles.RaceParticleProfile;
import org.bruskych.finesse_races.gameplay.races.vfx.AfterimageConfig;
import org.bruskych.finesse_races.gameplay.races.vfx.RaceVfxProfile;
import org.bruskych.finesse_races.gameplay.races.vfx.VfxTrigger;
import org.bruskych.finesse_races.gameplay.traits.*;
import org.bruskych.finesse_races.gameplay.traits.core.RaceTrait;

public class EnderianRace extends AbstractRace {

    // HITBOX
    private static final PlayerDimensionsProfile DIMENSIONS = PlayerDimensionsProfile.builder()
            .addToVanilla(Pose.STANDING, -0.1F, 0.5F)
            .addToVanilla(Pose.CROUCHING, -0.1F, 0.5F)
            .addToVanilla(Pose.SLEEPING, 0.05F, 0.05F)
            .eyeHeightOffset(Pose.STANDING, 0.5F)
            .eyeHeightOffset(Pose.CROUCHING, 0.5F)
            .build();

    // SIZE
    private static final PlayerAppearanceProfile APPEARANCE = PlayerAppearanceProfile.builder()
            .arms(4.0F, 0.0F, 0.0F).replaceArms(true)
            .legs(8.0F, 0.0F, 0.0F).replaceLegs(true)
            .build();

    @Override
    public PlayerAppearanceProfile getAppearanceProfile() {
        return APPEARANCE;
    }

    // PARTICLES
    private static final RaceParticleProfile PARTICLES = RaceParticleProfile.builder()
            .add(ParticleEmitterConfig.builder(ParticlePatternType.LEVITATE, FineParticles.ENDER_SPARK)
                    .interval(8)
                    .count(1)
                    .chance(0.75F)
                    .radius(0.35D)
                    .speed(0.075D)
                    .hideInFirstPerson(true)
                    .build())
            .build();

    @Override
    public RaceParticleProfile getParticleProfile() {
        return PARTICLES;
    }

    // VISUAL EFFECTS
    private static final ResourceLocation AFTERIMAGE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FinesseRaces.MOD_ID, "textures/vfx/enderian_afterimage.png");

    private static final RaceVfxProfile VFX = RaceVfxProfile.builder()
            .on(VfxTrigger.ON_TELEPORT, AfterimageConfig.builder()
                    .texture(AFTERIMAGE_TEXTURE)
                    .durationTicks(20)
                    .color(0xFFFFFF)
                    .startAlpha(0.45F)
                    .shakeIntensity(0.04F)
                    .build())
            .build();

    @Override
    public RaceVfxProfile getVfxProfile() {
        return VFX;
    }

    // ABILITIES
    private final List<RaceAbility> abilities = List.of(
            new EnderKinshipAbility(),
            new EnderSleepAbility(true, 40, 6.0F),
            new WaterDamageAbility(1.0F, 2.0F),
            new HeatResistanceAbility(0.5F, true, true),
            new EnderPearlMasteryAbility(1.5F, true, true),
            new EnderPsychosisAbility(32.0D, 0.025F, 0.06F, 0.50F),
            new EnderRegenAbility(20.0F, 1.0F, 10, 1.0F, 1.25F, 0.2F)
    );

    // ATTRIBUTES
    private final List<RaceTrait> traits = List.of(
            new StepHeightTrait(0.35D, "+0.35"),
            new BlockReachTrait(1.5D, "+1.5"),
            new EntityReachTrait(1.0D, "+1.0"),
            new MovementSpeedTrait(0.1D, "+10%"),
            new SwimSpeedTrait(-0.2D, "-20%"),
            new AttackDamageTrait(1.0D, "+1.0"),
            new MiningSpeedTrait(0.2F, "+20%"),
            new AttackSpeedTrait(0.15D, "+15%"),

            // Only for UI
            new EntitySizeTrait(DIMENSIONS, 0.5F, "+0.5")
    );

    public EnderianRace() {
        super(4, 2, 53, 34);
    }

    @Override
    public String getId() {
        return "enderian";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("race.finesse_races.enderian.name");
    }

    @Override
    public Component getDisplayStory() {
        return Component.translatable("race.finesse_races.enderian.story");
    }

    @Override
    public List<RaceAbility> getAbilities() {
        return abilities;
    }

    @Override
    public List<RaceTrait> getTraits() {
        return traits;
    }
}