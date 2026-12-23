package org.bruskych.finesse_races.client.vfx.core;

import net.minecraft.client.player.AbstractClientPlayer;

import org.bruskych.finesse_races.client.vfx.afterimage.AfterimageManager;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.vfx.AfterimageConfig;
import org.bruskych.finesse_races.gameplay.races.vfx.IVfxEffectConfig;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side registry mapping each {@link IVfxEffectConfig} class to its concrete {@link IVfxHandler}.
 */
public final class RaceVfxRegistry {

    private static final Map<Class<? extends IVfxEffectConfig>, IVfxHandler<?>> HANDLERS = new HashMap<>();

    static {
        register(AfterimageConfig.class, AfterimageManager::spawnFromPlayer);
    }

    /**
     * Prevents instantiation of this utility registry.
     */
    private RaceVfxRegistry() {
    }

    /**
     * Registers a client handler for a specific VFX configuration type.
     */
    public static <T extends IVfxEffectConfig> void register(Class<T> configClass, IVfxHandler<T> handler) {
        HANDLERS.put(configClass, handler);
    }

    /**
     * Dispatches a VFX configuration to its registered client handler.
     */
    @SuppressWarnings("unchecked")
    public static <T extends IVfxEffectConfig> void dispatch(
            AbstractClientPlayer player,
            AbstractRace race,
            T config,
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch
    ) {
        IVfxHandler<T> handler = (IVfxHandler<T>) HANDLERS.get(config.getClass());
        if (handler != null) {
            handler.trigger(player, race, config, x, y, z, bodyYaw, headYaw, headPitch);
        }
    }
}