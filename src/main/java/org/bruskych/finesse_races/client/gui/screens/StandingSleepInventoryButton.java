package org.bruskych.finesse_races.client.gui.screens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.RequestStandingSleepC2SPacket;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.abilities.modifiers.ISleepModifier;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;

/**
 * TEMPORARY test button injected into the vanilla {@link InventoryScreen} for races
 * that support standing sleep. Remove this class once the custom inventory UI is built.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StandingSleepInventoryButton {

    /**
     * Prevents instantiation of this client event subscriber.
     */
    private StandingSleepInventoryButton() {
    }

    /**
     * Adds a temporary standing-sleep button next to the survival inventory panel.
     */
    @SubscribeEvent
    public static void onInventoryInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen inventoryScreen)) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        AbstractRace race = RaceManager.getRaceOfPlayer(mc.player);
        if (race == null) {
            return;
        }

        ISleepModifier sleepMod = race.getSleepModifier();
        if (sleepMod == null || !sleepMod.canSleepStanding()) {
            return;
        }

        // Place neatly to the right of the vanilla inventory window
        int btnX = inventoryScreen.getGuiLeft() + inventoryScreen.getXSize() + 4;
        int btnY = inventoryScreen.getGuiTop();

        Button sleepButton = Button.builder(
                        Component.translatable("gui.finesse_races.button.sleep_standing"),
                        button -> {
                            mc.setScreen(null);
                            FRNetwork.sendToServer(new RequestStandingSleepC2SPacket());
                        }
                )
                .bounds(btnX, btnY, 72, 20)
                .build();

        event.addListener(sleepButton);
    }
}