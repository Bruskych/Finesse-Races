package org.bruskych.finesse_races.client.vfx.psychosis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import org.bruskych.finesse_races.core.init.FineSounds;
import org.bruskych.finesse_races.gameplay.abilities.core.psychosis.PsychosisManager;

/**
 * Looping client-side sound instance for Enderian Psychosis that smoothly scales
 * volume and pitch with the player's current psychosis intensity.
 */
public final class PsychosisSoundInstance extends AbstractTickableSoundInstance {

    // Peak volume at full psychosis intensity (1.0)
    private static final float MAX_VOLUME = 1.0F;

    // Pitch ramps from a low ominous hum to a tense high-pitched static
    private static final float MIN_PITCH = 0.85F;
    private static final float MAX_PITCH = 1.20F;

    // Volume multiplier in 3rd-person view (set to 0.0F for strictly 1st-person sound)
    private static final float THIRD_PERSON_VOLUME_SCALE = 0.45F;

    private final LocalPlayer player;

    /**
     * Creates a new looping psychosis sound attached to the local player.
     */
    public PsychosisSoundInstance(LocalPlayer player) {
        super(FineSounds.ENDERIAN_PSYCHOSIS_LOOP.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        // Plays directly "inside the player's head" with no 3D distance falloff
        this.relative = true;
        this.attenuation = Attenuation.NONE;
        this.volume = 0.01F;
        this.pitch = MIN_PITCH;
    }

    /**
     * Allows the sound engine to start this loop silently and fade it in smoothly.
     */
    @Override
    public boolean canStartSilent() {
        return true;
    }

    /**
     * Updates volume and pitch every client tick to match current psychosis intensity.
     */
    @Override
    public void tick() {
        if (this.player.isRemoved() || !this.player.isAlive()) {
            this.stop();
            return;
        }

        float intensity = PsychosisManager.getIntensity(this.player);
        if (intensity <= 0.01F) {
            this.stop();
            return;
        }

        boolean detached = Minecraft.getInstance().gameRenderer.getMainCamera().isDetached();
        float perspectiveScale = detached ? THIRD_PERSON_VOLUME_SCALE : 1.0F;

        // Quadratic curve keeps early stare subtle and makes peak intensity overwhelming
        float targetVolume = (intensity * intensity * MAX_VOLUME) * perspectiveScale;
        float targetPitch = Mth.lerp(intensity, MIN_PITCH, MAX_PITCH);

        this.volume = Mth.lerp(0.25F, this.volume, targetVolume);
        this.pitch = Mth.lerp(0.20F, this.pitch, targetPitch);
    }
}