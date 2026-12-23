package org.bruskych.finesse_races.client.vfx.afterimage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import org.bruskych.finesse_races.client.render.player.RaceSkinResolver;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.vfx.AfterimageConfig;

/**
 * Lightweight client-side snapshot of a player's pose, arm actions, race appearance,
 * and fade progress used to render a ghostly shaking silhouette.
 */
public final class AfterimageInstance {

    public final double x, y, z;
    public final float bodyYaw;
    public final float netHeadYaw;
    public final float headPitch;
    public final float walkPos;
    public final float walkSpeed;
    public final boolean crouching;
    public final boolean slim;
    public final boolean rightHandItem;
    public final boolean leftHandItem;
    public final boolean usingRightHand;
    public final boolean usingLeftHand;
    public final float attackAnim;
    public final HumanoidArm mainArm;
    public final AbstractRace race;
    public final ResourceLocation skinTexture;
    public final RaceSkinResolver.ResolvedLimbTextures resolvedTextures;
    public final AfterimageConfig config;
    public final long randomSeed;

    private int ageTicks = 0;

    /**
     * Captures a frozen visual snapshot of the player at the moment the VFX triggered.
     */
    public AfterimageInstance(
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch,
            float walkPos, float walkSpeed,
            boolean crouching, boolean slim,
            boolean rightHandItem, boolean leftHandItem,
            boolean usingRightHand, boolean usingLeftHand,
            float attackAnim, HumanoidArm mainArm,
            AbstractRace race,
            ResourceLocation skinTexture,
            RaceSkinResolver.ResolvedLimbTextures resolvedTextures,
            AfterimageConfig config,
            long randomSeed
    ) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.bodyYaw = bodyYaw;
        this.netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);
        this.headPitch = headPitch;
        this.walkPos = walkPos;
        this.walkSpeed = walkSpeed;
        this.crouching = crouching;
        this.slim = slim;
        this.rightHandItem = rightHandItem;
        this.leftHandItem = leftHandItem;
        this.usingRightHand = usingRightHand;
        this.usingLeftHand = usingLeftHand;
        this.attackAnim = attackAnim;
        this.mainArm = mainArm;
        this.race = race;
        this.skinTexture = skinTexture;
        this.resolvedTextures = resolvedTextures;
        this.config = config;
        this.randomSeed = randomSeed;
    }

    /**
     * Advances the silhouette's lifetime by one client tick.
     *
     * @return {@code true} if the silhouette has expired and should be removed
     */
    public boolean tick() {
        this.ageTicks++;
        return this.ageTicks >= this.config.getDurationTicks();
    }

    /**
     * Computes the smoothly interpolated quadratic ease-out opacity for the current render frame.
     */
    public float getAlpha(float partialTick) {
        float progress = (this.ageTicks + partialTick) / (float) this.config.getDurationTicks();
        float remaining = Mth.clamp(1.0F - progress, 0.0F, 1.0F);
        return this.config.getStartAlpha() * remaining * remaining;
    }

    /** Returns the current age in ticks. */
    public int getAgeTicks() {
        return this.ageTicks;
    }
}