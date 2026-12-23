package org.bruskych.finesse_races.gameplay.races.vfx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable collection of visual effects attached to a race, indexed by {@link VfxTrigger}.
 */
public final class RaceVfxProfile {

    // Shared empty profile for races without custom VFX
    public static final RaceVfxProfile EMPTY = new RaceVfxProfile(Collections.emptyMap());

    private final Map<VfxTrigger, List<IVfxEffectConfig>> effectsByTrigger;

    /**
     * Constructs an immutable VFX profile backed by an {@link EnumMap}.
     */
    private RaceVfxProfile(Map<VfxTrigger, List<IVfxEffectConfig>> source) {
        if (source.isEmpty()) {
            this.effectsByTrigger = Collections.emptyMap();
            return;
        }
        EnumMap<VfxTrigger, List<IVfxEffectConfig>> copy = new EnumMap<>(VfxTrigger.class);
        for (Map.Entry<VfxTrigger, List<IVfxEffectConfig>> entry : source.entrySet()) {
            copy.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        this.effectsByTrigger = copy;
    }

    /**
     * Returns {@code true} if this profile has at least one effect bound to the given trigger.
     */
    public boolean hasTrigger(VfxTrigger trigger) {
        return !getEffects(trigger).isEmpty();
    }

    /**
     * Returns all VFX configurations bound to the given trigger, or an empty list.
     */
    public List<IVfxEffectConfig> getEffects(VfxTrigger trigger) {
        return this.effectsByTrigger.getOrDefault(trigger, Collections.emptyList());
    }

    /**
     * Creates a new fluent builder for assembling a {@link RaceVfxProfile}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for binding visual effects to triggers on a race.
     */
    public static final class Builder {

        private final Map<VfxTrigger, List<IVfxEffectConfig>> map = new EnumMap<>(VfxTrigger.class);

        /**
         * Binds a visual effect configuration to a specific trigger event.
         */
        public Builder on(VfxTrigger trigger, IVfxEffectConfig config) {
            Objects.requireNonNull(trigger, "Trigger cannot be null");
            Objects.requireNonNull(config, "VFX config cannot be null");
            this.map.computeIfAbsent(trigger, k -> new ArrayList<>()).add(config);
            return this;
        }

        /**
         * Finalizes and returns the immutable {@link RaceVfxProfile}.
         */
        public RaceVfxProfile build() {
            return this.map.isEmpty() ? EMPTY : new RaceVfxProfile(this.map);
        }
    }
}