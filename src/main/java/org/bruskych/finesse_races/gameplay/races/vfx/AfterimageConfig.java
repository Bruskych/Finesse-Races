package org.bruskych.finesse_races.gameplay.races.vfx;

import net.minecraft.resources.ResourceLocation;

/**
 * Immutable configuration for a ghostly player silhouette (afterimage) VFX.
 */
public final class AfterimageConfig implements IVfxEffectConfig {

    private final int durationTicks;
    private final float red;
    private final float green;
    private final float blue;
    private final float startAlpha;
    private final float shakeIntensity;
    private final int cooldownTicks;
    private final ResourceLocation texture;

    /**
     * Constructs a validated afterimage config from its builder.
     */
    private AfterimageConfig(Builder builder) {
        this.durationTicks = builder.durationTicks;
        this.red = ((builder.colorRgb >> 16) & 0xFF) / 255.0F;
        this.green = ((builder.colorRgb >> 8) & 0xFF) / 255.0F;
        this.blue = (builder.colorRgb & 0xFF) / 255.0F;
        this.startAlpha = builder.startAlpha;
        this.shakeIntensity = builder.shakeIntensity;
        this.cooldownTicks = builder.cooldownTicks;
        this.texture = builder.texture;
    }

    /** Returns how many ticks the silhouette remains visible before fully fading out. */
    public int getDurationTicks() { return this.durationTicks; }

    /** Returns the normalized red tint component {@code [0.0, 1.0]}. */
    public float getRed() { return this.red; }

    /** Returns the normalized green tint component {@code [0.0, 1.0]}. */
    public float getGreen() { return this.green; }

    /** Returns the normalized blue tint component {@code [0.0, 1.0]}. */
    public float getBlue() { return this.blue; }

    /** Returns the initial opacity of the silhouette {@code [0.0, 1.0]}. */
    public float getStartAlpha() { return this.startAlpha; }

    /** Returns the maximum random position jitter (in blocks) applied while shaking. */
    public float getShakeIntensity() { return this.shakeIntensity; }

    /** Returns the minimum tick cooldown between spawns of this afterimage. */
    @Override
    public int getCooldownTicks() { return this.cooldownTicks; }

    /** Returns the custom 64x64 silhouette texture, or {@code null} to use the player's own skin. */
    public ResourceLocation getTexture() { return this.texture; }

    /** Creates a new fluent builder for an {@link AfterimageConfig}. */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for configuring {@link AfterimageConfig} instances.
     */
    public static final class Builder {

        private int durationTicks = 15;
        private int colorRgb = 0xFFFFFF;
        private float startAlpha = 0.35F;
        private float shakeIntensity = 0.04F;
        private int cooldownTicks = 0;
        private ResourceLocation texture = null;

        /** Sets the silhouette lifetime in ticks (20 ticks = 1 second). */
        public Builder durationTicks(int ticks) {
            this.durationTicks = Math.max(1, ticks);
            return this;
        }

        /** Sets the RGB tint color ({@code 0xFFFFFF} keeps the texture's original colors). */
        public Builder color(int rgb) {
            this.colorRgb = rgb;
            return this;
        }

        /** Sets the initial opacity, clamped to {@code [0.05, 1.0]}. */
        public Builder startAlpha(float alpha) {
            this.startAlpha = Math.max(0.05F, Math.min(1.0F, alpha));
            return this;
        }

        /** Sets the jitter amplitude in blocks (0 = no shaking). */
        public Builder shakeIntensity(float intensity) {
            this.shakeIntensity = Math.max(0.0F, intensity);
            return this;
        }

        /** Sets the server-side cooldown in ticks to prevent spam during rapid damage. */
        public Builder cooldownTicks(int ticks) {
            this.cooldownTicks = Math.max(0, ticks);
            return this;
        }

        /** Sets a custom 64x64 silhouette texture (e.g., {@code textures/vfx/enderian_afterimage.png}). */
        public Builder texture(ResourceLocation texture) {
            this.texture = texture;
            return this;
        }

        /** Builds and returns the immutable {@link AfterimageConfig}. */
        public AfterimageConfig build() {
            return new AfterimageConfig(this);
        }
    }
}