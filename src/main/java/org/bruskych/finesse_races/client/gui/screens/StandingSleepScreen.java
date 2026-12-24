package org.bruskych.finesse_races.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.StopStandingSleepC2SPacket;

import org.jetbrains.annotations.NotNull;

/**
 * Custom sleep overlay screen for bedless standing sleep.
 * Preserves chat input, draws a smooth fade-to-black overlay without touching the camera,
 * and provides a dedicated "Wake Up" button.
 */
public class StandingSleepScreen extends ChatScreen {

    private static final int FADE_DURATION_TICKS = 100;
    private static final float MAX_DARKNESS_ALPHA = 0.85F;

    private int sleepTicks = 0;
    private boolean wakePacketSent = false;

    /**
     * Creates a new standing sleep screen with an empty chat input line.
     */
    public StandingSleepScreen() {
        super("");
    }

    /**
     * Adds the centered "Wake Up" button near the bottom of the screen.
     */
    @Override
    protected void init() {
        super.init();
        Button wakeUpButton = Button.builder(
                        Component.translatable("gui.finesse_races.button.wake_up"),
                        button -> this.wakeUpAndClose()
                )
                .bounds(this.width / 2 - 100, this.height - 40, 200, 20)
                .build();
        this.addRenderableWidget(wakeUpButton);
    }

    /**
     * Advances the smooth fade-to-black timer once per client tick.
     */
    @Override
    public void tick() {
        super.tick();
        if (this.sleepTicks < FADE_DURATION_TICKS) {
            this.sleepTicks++;
        }
    }

    /**
     * Draws a smooth sleep darkening overlay behind the chat box and "Wake Up" button.
     */
    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float progress = Mth.clamp((this.sleepTicks + partialTick) / (float) FADE_DURATION_TICKS, 0.0F, 1.0F);
        int alpha = (int) (progress * MAX_DARKNESS_ALPHA * 255.0F);
        if (alpha > 0) {
            int argb = (alpha << 24);
            graphics.fill(0, 0, this.width, this.height, argb);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * Keeps singleplayer world ticks running while sleeping (identical to vanilla sleep).
     */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * Wakes the player up on the server when closing the screen (e.g., pressing ESC).
     */
    @Override
    public void onClose() {
        this.sendWakeUpIfNeeded();
        super.onClose();
    }

    /**
     * Closes the screen when the server has already ended sleep (morning, damage, or Nether/End wake-up).
     */
    public void closeFromServer() {
        this.wakePacketSent = true;
        if (this.minecraft != null && this.minecraft.screen == this) {
            this.minecraft.setScreen(null);
        }
    }

    /**
     * Sends the wake-up packet and closes this screen immediately.
     */
    private void wakeUpAndClose() {
        this.sendWakeUpIfNeeded();
        if (this.minecraft != null) {
            this.minecraft.setScreen(null);
        }
    }

    /**
     * Sends {@link StopStandingSleepC2SPacket} at most once per sleep session.
     */
    private void sendWakeUpIfNeeded() {
        if (!this.wakePacketSent) {
            this.wakePacketSent = true;
            FRNetwork.sendToServer(new StopStandingSleepC2SPacket());
        }
    }
}