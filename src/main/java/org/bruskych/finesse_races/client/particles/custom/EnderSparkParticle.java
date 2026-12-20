package org.bruskych.finesse_races.client.particles.custom;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Custom client-side particle for Enderian sparks with gentle floating motion and smooth fade-out.
 */
public class EnderSparkParticle extends TextureSheetParticle {

    private final SpriteSet sprites;
    private static final int FRAME_COUNT = 5;

    /**
     * Initializes position, velocity, size, and lifetime for a newly spawned spark particle.
     */
    protected EnderSparkParticle(
            ClientLevel level,
            double x, double y, double z,
            double xd, double yd, double zd,
            SpriteSet sprites
    ) {
        super(level, x, y, z, xd, yd, zd);
        this.sprites = sprites;

        this.xd = xd;
        this.yd = yd;
        this.zd = zd;

        // Visual size, lifetime (in ticks), and zero gravity for floating feel
        this.quadSize = 0.08F + this.random.nextFloat() * 0.05F;
        this.lifetime = 40 + this.random.nextInt(30);
        this.gravity = 0.0F;
        this.friction = 0.96F;
        this.hasPhysics = false;

        this.setSprite(sprites.get(0, FRAME_COUNT - 1));
    }

    /**
     * Updates particle animation frame and fades alpha out smoothly over its lifetime.
     */
    @Override
    public void tick() {
        super.tick();
        if (!this.removed) {
            int frame = Math.min(FRAME_COUNT - 1, (this.age * FRAME_COUNT) / this.lifetime);
            this.setSprite(this.sprites.get(frame, FRAME_COUNT - 1));
        }
    }

    /**
     * Uses translucent particle sheet so alpha fade-out renders smoothly.
     */
    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /**
     * Factory registered on the client to instantiate {@link EnderSparkParticle} with its texture sprites.
     */
    public static class Provider implements ParticleProvider<SimpleParticleType> {

        private final SpriteSet sprites;

        /**
         * Stores the sprite set loaded from {@code assets/finesse_races/particles/ender_spark.json}.
         */
        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        /**
         * Creates a new {@link EnderSparkParticle} instance when spawned in the client world.
         */
        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level,
                double x, double y, double z,
                double xd, double yd, double zd
        ) {
            return new EnderSparkParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}