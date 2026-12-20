package org.bruskych.finesse_races.gameplay.races.particles;

import net.minecraft.core.particles.ParticleOptions;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Immutable configuration for a single race particle emitter.
 * Pairs a behavior template ({@link ParticlePatternType}) with its particle type,
 * timing, speed, spread radius, and activation condition.
 */
public final class ParticleEmitterConfig {

    private final ParticlePatternType patternType;
    private final Supplier<? extends ParticleOptions> particleSupplier;
    private final int intervalTicks;
    private final int count;
    private final float chance;
    private final double radius;
    private final double speed;
    private final boolean hideInFirstPerson;
    private final IParticleCondition condition;

    /**
     * Constructs a validated emitter config from its builder.
     */
    private ParticleEmitterConfig(Builder builder) {
        this.patternType = builder.patternType;
        this.particleSupplier = builder.particleSupplier;
        this.intervalTicks = builder.intervalTicks;
        this.count = builder.count;
        this.chance = builder.chance;
        this.radius = builder.radius;
        this.speed = builder.speed;
        this.hideInFirstPerson = builder.hideInFirstPerson;
        this.condition = builder.condition;
    }

    /**
     * Returns the behavior template used to position and accelerate spawned particles.
     */
    public ParticlePatternType getPatternType() {
        return this.patternType;
    }

    /**
     * Resolves and returns the {@link ParticleOptions} (vanilla or custom particle type) to spawn.
     */
    public ParticleOptions getParticle() {
        return this.particleSupplier.get();
    }

    /**
     * Returns how many ticks must pass between spawn attempts.
     */
    public int getIntervalTicks() {
        return this.intervalTicks;
    }

    /**
     * Returns how many particles are emitted per successful spawn attempt.
     */
    public int getCount() {
        return this.count;
    }

    /**
     * Returns the spawn probability per attempt in the range {@code (0.0, 1.0]}.
     */
    public float getChance() {
        return this.chance;
    }

    /**
     * Returns the extra horizontal spread radius (in blocks) around the player's hitbox.
     */
    public double getRadius() {
        return this.radius;
    }

    /**
     * Returns the base velocity magnitude applied to each spawned particle.
     */
    public double getSpeed() {
        return this.speed;
    }

    /**
     * Returns {@code true} if particles should be hidden for the local player in first-person view.
     */
    public boolean shouldHideInFirstPerson() {
        return this.hideInFirstPerson;
    }

    /**
     * Returns the condition predicate controlling when this emitter is active.
     */
    public IParticleCondition getCondition() {
        return this.condition;
    }

    /**
     * Creates a new builder for a particle emitter with the required template and particle type.
     *
     * @param patternType      the behavior template to use
     * @param particleSupplier lazy supplier returning vanilla or custom {@link ParticleOptions}
     * @return a new {@link Builder} instance
     */
    public static Builder builder(ParticlePatternType patternType, Supplier<? extends ParticleOptions> particleSupplier) {
        return new Builder(patternType, particleSupplier);
    }

    /**
     * Fluent builder for configuring and validating {@link ParticleEmitterConfig} instances.
     */
    public static final class Builder {

        private final ParticlePatternType patternType;
        private final Supplier<? extends ParticleOptions> particleSupplier;
        private int intervalTicks = 5;
        private int count = 1;
        private float chance = 1.0F;
        private double radius = 0.3D;
        private double speed = 0.05D;
        private boolean hideInFirstPerson = true;
        private IParticleCondition condition = IParticleCondition.ALWAYS;

        /**
         * Initializes the builder with mandatory template and particle supplier.
         */
        private Builder(ParticlePatternType patternType, Supplier<? extends ParticleOptions> particleSupplier) {
            this.patternType = Objects.requireNonNull(patternType, "Pattern type cannot be null");
            this.particleSupplier = Objects.requireNonNull(particleSupplier, "Particle supplier cannot be null");
        }

        /**
         * Sets the tick interval between spawn attempts (minimum 1 tick).
         */
        public Builder interval(int ticks) {
            this.intervalTicks = Math.max(1, ticks);
            return this;
        }

        /**
         * Sets the number of particles spawned per attempt (minimum 1).
         */
        public Builder count(int count) {
            this.count = Math.max(1, count);
            return this;
        }

        /**
         * Sets the probability of spawning on each interval tick, clamped to {@code [0.0, 1.0]}.
         */
        public Builder chance(float chance) {
            this.chance = Math.max(0.0F, Math.min(1.0F, chance));
            return this;
        }

        /**
         * Sets the extra horizontal spread radius (in blocks) around the player's hitbox.
         */
        public Builder radius(double radius) {
            this.radius = Math.max(0.0D, radius);
            return this;
        }

        /**
         * Sets the particle movement speed multiplier.
         */
        public Builder speed(double speed) {
            this.speed = Math.max(0.0D, speed);
            return this;
        }

        /**
         * Controls whether particles are suppressed in first-person camera mode for the local player.
         */
        public Builder hideInFirstPerson(boolean hide) {
            this.hideInFirstPerson = hide;
            return this;
        }

        /**
         * Sets the condition under which this emitter is active.
         */
        public Builder condition(IParticleCondition condition) {
            this.condition = Objects.requireNonNull(condition, "Condition cannot be null");
            return this;
        }

        /**
         * Builds and returns the immutable {@link ParticleEmitterConfig}.
         */
        public ParticleEmitterConfig build() {
            return new ParticleEmitterConfig(this);
        }
    }
}