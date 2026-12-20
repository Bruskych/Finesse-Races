package org.bruskych.finesse_races.core.init;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import org.bruskych.finesse_races.core.FinesseRaces;

/**
 * Handles the registration of custom particle types for the mod using Forge's DeferredRegister.
 */
public final class FineParticles {

    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, FinesseRaces.MOD_ID);

    // Custom levitating spark particle for the Enderian race
    public static final RegistryObject<SimpleParticleType> ENDER_SPARK =
            PARTICLES.register("ender_spark", () -> new SimpleParticleType(false));

    /**
     * Prevents instantiation of this registry holder.
     */
    private FineParticles() {
    }

    /**
     * Attaches the particle DeferredRegister to the mod event bus.
     */
    public static void register(IEventBus eventBus) {
        PARTICLES.register(eventBus);
    }
}