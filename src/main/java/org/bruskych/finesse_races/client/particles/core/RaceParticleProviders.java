package org.bruskych.finesse_races.client.particles.core;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.client.particles.custom.EnderSparkParticle;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.core.init.FineParticles;

/**
 * Registers client-side particle factories (providers) on the MOD event bus.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RaceParticleProviders {

    /**
     * Prevents instantiation of this event subscriber.
     */
    private RaceParticleProviders() {
    }

    /**
     * Binds each custom {@code ParticleType} to its client sprite-based provider.
     */
    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(FineParticles.ENDER_SPARK.get(), EnderSparkParticle.Provider::new);
    }
}