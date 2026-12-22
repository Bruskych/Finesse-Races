package org.bruskych.finesse_races.client.gui.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.EventPriority;

import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.client.gui.screens.RaceSelectionScreen;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_regen.RegenReserveManager;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.IFoodSystemModifier;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;

/**
 * Replaces the vanilla hunger HUD overlay with the custom regeneration reserve bar
 * using 9x9 icons from {@code assets/finesse_races/textures/gui/icons.png} (256x256).
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RegenReserveHudOverlay {

    private static final ResourceLocation ICONS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FinesseRaces.MOD_ID, "textures/gui/icons.png");

    private static final int ICON_SIZE = 9;
    private static final int SHEET_SIZE = 256;
    private static final int CELL_COUNT = 10;

    // Single-row layout on icons.png (v = 0), each icon is 9x9 pixels
    private static final int ROW_V = 0;
    private static final int U_EMPTY = 0;
    private static final int U_NORMAL_FULL = 9;
    private static final int U_NORMAL_HALF = 18;
    private static final int U_HUNGER_FULL = 27;
    private static final int U_HUNGER_HALF = 36;
    private static final int U_SATURATION_FULL = 45;
    private static final int U_SATURATION_HALF = 54;

    /**
     * Prevents instantiation of this client HUD event subscriber.
     */
    private RegenReserveHudOverlay() {
    }

    /**
     * Intercepts vanilla food bar rendering and draws the regeneration reserve bar in its place.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderFoodOverlay(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() != VanillaGuiOverlay.FOOD_LEVEL.type()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null
                || mc.options.hideGui
                || mc.screen instanceof RaceSelectionScreen
                || mc.gameMode == null
                || !mc.gameMode.canHurtPlayer()) {
            return;
        }

        AbstractRace race = RaceManager.getRaceOfPlayer(player);
        if (race == null) {
            return;
        }

        IFoodSystemModifier foodMod = race.getFoodSystemModifier();
        if (foodMod == null || !foodMod.replacesHungerWithRegen()) {
            return;
        }

        // Hide vanilla hunger bar
        event.setCanceled(true);

        if (!(mc.gui instanceof ForgeGui forgeGui)) {
            return;
        }

        renderReserveBar(event.getGuiGraphics(), forgeGui, player,
                event.getWindow().getGuiScaledWidth(),
                event.getWindow().getGuiScaledHeight());
    }

    /**
     * Draws 10 regeneration reserve icons right-to-left and advances {@code ForgeGui.rightHeight}
     * so air bubbles and modded HUD bars stack cleanly above it.
     */
    private static void renderReserveBar(
            GuiGraphics graphics,
            ForgeGui forgeGui,
            Player player,
            int screenWidth,
            int screenHeight
    ) {
        float reserve = RegenReserveManager.getReserve(player);
        float maxReserve = Math.max(1.0F, RegenReserveManager.getClientMaxReserve(player));

        // Scale current reserve onto 20 half-cells (10 full icons)
        int halfCells = Mth.ceil((reserve / maxReserve) * (CELL_COUNT * 2));

        boolean hasHunger = player.hasEffect(MobEffects.HUNGER);
        boolean hasSaturation = player.hasEffect(MobEffects.SATURATION);

        int fullU = U_NORMAL_FULL;
        int halfU = U_NORMAL_HALF;
        if (hasHunger) {
            fullU = U_HUNGER_FULL;
            halfU = U_HUNGER_HALF;
        } else if (hasSaturation) {
            fullU = U_SATURATION_FULL;
            halfU = U_SATURATION_HALF;
        }

        int right = screenWidth / 2 + 91;
        int baseTop = screenHeight - forgeGui.rightHeight;
        // Advance rightHeight so bubbles and third-party HUD mods render above our bar
        forgeGui.rightHeight += 10;

        for (int i = 0; i < CELL_COUNT; i++) {
            int x = right - i * 8 - 9;
            int y = baseTop;

            // Subtle vanilla-style jitter when affected by Hunger
            if (hasHunger && (player.tickCount % 3 == 0)) {
                y += (player.getRandom().nextInt(3) - 1);
            }

            // Always draw the shared empty cell frame first
            graphics.blit(ICONS_TEXTURE, x, y, U_EMPTY, ROW_V, ICON_SIZE, ICON_SIZE, SHEET_SIZE, SHEET_SIZE);

            int cellThreshold = i * 2 + 1;
            if (halfCells > cellThreshold) {
                graphics.blit(ICONS_TEXTURE, x, y, fullU, ROW_V, ICON_SIZE, ICON_SIZE, SHEET_SIZE, SHEET_SIZE);
            } else if (halfCells == cellThreshold) {
                graphics.blit(ICONS_TEXTURE, x, y, halfU, ROW_V, ICON_SIZE, ICON_SIZE, SHEET_SIZE, SHEET_SIZE);
            }
        }
    }
}