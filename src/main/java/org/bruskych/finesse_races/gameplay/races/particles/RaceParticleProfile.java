package org.bruskych.finesse_races.gameplay.races.particles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable collection of particle emitters attached to a race.
 * Mirrors {@code PlayerAppearanceProfile} so races can declare ambient VFX cleanly.
 */
public final class RaceParticleProfile {

    // Shared empty profile for races without ambient particles
    public static final RaceParticleProfile EMPTY = new RaceParticleProfile(Collections.emptyList());

    private final List<ParticleEmitterConfig> emitters;

    /**
     * Creates a profile backed by an unmodifiable list of emitter configs.
     */
    private RaceParticleProfile(List<ParticleEmitterConfig> emitters) {
        this.emitters = emitters.isEmpty() ? Collections.emptyList() : List.copyOf(emitters);
    }

    /**
     * Returns all particle emitters configured for this race.
     */
    public List<ParticleEmitterConfig> getEmitters() {
        return this.emitters;
    }

    /**
     * Returns {@code true} if this profile defines no particle emitters.
     */
    public boolean isEmpty() {
        return this.emitters.isEmpty();
    }

    /**
     * Creates a new fluent builder for assembling a {@link RaceParticleProfile}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for registering one or more particle emitters on a race.
     */
    public static final class Builder {

        private final List<ParticleEmitterConfig> emitters = new ArrayList<>();

        /**
         * Adds a particle emitter configuration to this race profile.
         */
        public Builder add(ParticleEmitterConfig emitter) {
            this.emitters.add(Objects.requireNonNull(emitter, "Emitter config cannot be null"));
            return this;
        }

        /**
         * Finalizes and returns an immutable {@link RaceParticleProfile}.
         */
        public RaceParticleProfile build() {
            return this.emitters.isEmpty() ? EMPTY : new RaceParticleProfile(this.emitters);
        }
    }
}