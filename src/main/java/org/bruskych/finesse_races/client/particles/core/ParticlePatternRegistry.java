package org.bruskych.finesse_races.client.particles.core;

import org.bruskych.finesse_races.client.particles.LevitatingParticlePattern;
import org.bruskych.finesse_races.gameplay.races.particles.ParticlePatternType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Client-side registry mapping each {@link ParticlePatternType} enum value
 * to its concrete {@link IParticlePattern} implementation with O(1) lookup.
 */
public final class ParticlePatternRegistry {

    // EnumMap is array-backed, providing O(1) lookup with zero hashing overhead
    private static final Map<ParticlePatternType, IParticlePattern> PATTERNS = new EnumMap<>(ParticlePatternType.class);

    static {
        register(ParticlePatternType.LEVITATE, new LevitatingParticlePattern());
    }

    /**
     * Prevents instantiation of this utility registry.
     */
    private ParticlePatternRegistry() {
    }

    /**
     * Registers a pattern implementation for the given pattern type.
     */
    public static void register(ParticlePatternType type, IParticlePattern pattern) {
        PATTERNS.put(type, pattern);
    }

    /**
     * Retrieves the pattern implementation for the given type, or {@code null} if unregistered.
     */
    public static IParticlePattern get(ParticlePatternType type) {
        return PATTERNS.get(type);
    }
}