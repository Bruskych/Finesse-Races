package org.bruskych.finesse_races.client.particles;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.bruskych.finesse_races.client.particles.core.IParticlePattern;
import org.bruskych.finesse_races.gameplay.races.particles.ParticleEmitterConfig;

/**
 * Particle behavior template that spawns particles around the player's body
 * with gentle levitating motion, similar to a vanilla Enderman.
 */
public final class LevitatingParticlePattern implements IParticlePattern {

    /**
     * Spawns levitating particles distributed around the player's dynamic hitbox.
     */
    @Override
    public void spawn(Level level, Player player, ParticleEmitterConfig config, RandomSource random) {
        ParticleOptions particle = config.getParticle();
        if (particle == null) {
            return;
        }

        // Adapt spread dynamically to custom race hitboxes (e.g., Dwarf 1.5 vs Enderian 2.5)
        double spreadX = player.getBbWidth() + config.getRadius();
        double height = player.getBbHeight();
        double speed = config.getSpeed();

        for (int i = 0; i < config.getCount(); i++) {
            double x = player.getX() + (random.nextDouble() - 0.5D) * spreadX;
            double y = player.getY() + random.nextDouble() * height;
            double z = player.getZ() + (random.nextDouble() - 0.5D) * spreadX;

            // Slight upward bias creates a gentle levitation feel
            double vx = (random.nextDouble() - 0.5D) * speed;
            double vy = (random.nextDouble() - 0.3D) * speed;
            double vz = (random.nextDouble() - 0.5D) * speed;

            level.addParticle(particle, x, y, z, vx, vy, vz);
        }
    }
}