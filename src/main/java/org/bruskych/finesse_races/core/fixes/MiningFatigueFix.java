package org.bruskych.finesse_races.core.fixes;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.core.FRConfig;
import org.bruskych.finesse_races.core.FinesseRaces;

/**
 * Fixes vanilla bug MC-279819 where Mining Fatigue III+ applied a 10x harsher penalty
 * due to a typo ({@code 0.0027F} instead of {@code 0.027F} and {@code 0.00081F} instead of {@code 0.3^level}).
 * <p>
 * <b>Version scope:</b> Needed only for Minecraft versions prior to 26.3 (including 1.20.1).
 * Remove this class when porting the mod to Minecraft 26.3+.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MiningFatigueFix {

    // Broken vanilla multipliers hardcoded in Player#getDigSpeed on MC 1.20.1
    private static final float BROKEN_LEVEL_3 = 0.0027F;
    private static final float BROKEN_LEVEL_4_PLUS = 8.1E-4F;

    /**
     * Prevents instantiation of this vanilla bugfix subscriber.
     */
    private MiningFatigueFix() {
    }

    /**
     * Replaces the broken vanilla Mining Fatigue III+ multiplier with {@code Math.pow(0.3, level)}.
     * Runs at {@link EventPriority#HIGHEST} so race traits and other mods calculate on top of the fixed speed.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!FRConfig.COMMON.fixVanillaMiningFatigue.get()) {
            return;
        }

        Player player = event.getEntity();
        MobEffectInstance fatigue = player.getEffect(MobEffects.DIG_SLOWDOWN);
        if (fatigue == null) {
            return;
        }

        int amplifier = fatigue.getAmplifier();
        // Levels I (amp 0) and II (amp 1) are already correct in vanilla (0.3 and 0.09)
        if (amplifier < 2) {
            return;
        }

        int level = amplifier + 1;
        float brokenVanillaFactor = (amplifier == 2) ? BROKEN_LEVEL_3 : BROKEN_LEVEL_4_PLUS;
        float fixedFactor = (float) Math.pow(0.3D, level);

        // Undo vanilla's broken multiplier and apply the mathematically correct 0.3^level factor
        float correctedSpeed = event.getNewSpeed() * (fixedFactor / brokenVanillaFactor);
        event.setNewSpeed(correctedSpeed);
    }
}