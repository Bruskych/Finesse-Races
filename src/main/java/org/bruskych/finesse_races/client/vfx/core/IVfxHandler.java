package org.bruskych.finesse_races.client.vfx.core;

import net.minecraft.client.player.AbstractClientPlayer;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.vfx.IVfxEffectConfig;

/**
 * Client-side strategy interface responsible for spawning or activating a specific VFX type.
 */
@FunctionalInterface
public interface IVfxHandler<T extends IVfxEffectConfig> {

    /**
     * Executes the visual effect on the client for the given player and world snapshot.
     */
    void trigger(
            AbstractClientPlayer player,
            AbstractRace race,
            T config,
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch
    );
}