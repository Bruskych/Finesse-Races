package org.bruskych.finesse_races.client.vfx.psychosis;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import org.bruskych.finesse_races.client.gui.screens.RaceSelectionScreen;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.abilities.core.psychosis.PsychosisManager;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/**
 * Client-side audio and visual effects for Enderian Psychosis:
 * looping ambient sound, calm camera shake, subtle FOV pull-in, and a first-person
 * square-border End-crack overlay whose colors and alpha are sampled from
 * {@code assets/finesse_races/textures/vfx/psychosis_palette.png}.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PsychosisClientHandler {

    private static final Logger LOGGER = LogUtils.getLogger();

    // Fixed GUI pixel size per cell -> guarantees 1:1 square cells on any aspect ratio
    private static final int CELL_SIZE = 1;

    // Intensity threshold below which all psychosis visuals and audio remain idle
    private static final float MIN_ACTIVE_INTENSITY = 0.01F;

    // Subtle camera FOV pull-in at peak psychosis intensity (8% zoom)
    private static final double MAX_FOV_PULL_IN = 0.08D;

    // Pattern geometry settings
    private static final float MAX_INWARD_REACH = 0.78F;
    private static final float BORDER_BAND_WIDTH = 0.34F;
    private static final float WAVE_SCALE = 0.20F;

    private static final ResourceLocation PALETTE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            FinesseRaces.MOD_ID, "textures/vfx/psychosis_palette.png"
    );
    private static final ResourceLocation PROCEDURAL_NOISE_ID = ResourceLocation.fromNamespaceAndPath(
            FinesseRaces.MOD_ID, "dynamic/psychosis_noise"
    );

    // Active palette of full ABGR colors (preserving exact alpha from psychosis_palette.png)
    private static int[] paletteAbgr = buildFallbackPurplePalette();

    private static int gridW = 0;
    private static int gridH = 0;
    private static float[] distFromCenter = new float[0];
    private static DynamicTexture noiseTexture;
    private static NativeImage noiseImage;
    private static PsychosisSoundInstance activeSound;
    private static float patternTime = 0.0F;

    /**
     * Prevents instantiation of this client event subscriber.
     */
    private PsychosisClientHandler() {
    }

    /**
     * Reloads the overlay color palette (preserving exact per-pixel alpha) from
     * {@code assets/finesse_races/textures/vfx/psychosis_palette.png} on startup and on F3 + T.
     */
    public static void reloadPalette(ResourceManager resourceManager) {
        Optional<Resource> resourceOpt = resourceManager.getResource(PALETTE_TEXTURE);
        if (resourceOpt.isEmpty()) {
            paletteAbgr = buildFallbackPurplePalette();
            return;
        }

        try (InputStream in = resourceOpt.get().open(); NativeImage img = NativeImage.read(in)) {
            int w = img.getWidth();
            int h = img.getHeight();
            int[] temp = new int[w * h];
            int count = 0;

            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int abgr = img.getPixelRGBA(x, y);
                    // Ignore only fully transparent pixels; preserve exact alpha for all visible pixels
                    if (((abgr >>> 24) & 0xFF) > 0) {
                        temp[count++] = abgr;
                    }
                }
            }

            if (count > 0) {
                int[] sampled = new int[count];
                System.arraycopy(temp, 0, sampled, 0, count);
                paletteAbgr = sampled;
            } else {
                paletteAbgr = buildFallbackPurplePalette();
            }
        } catch (IOException e) {
            LOGGER.warn("[Finesse Races] Failed to read psychosis palette '{}': {}", PALETTE_TEXTURE, e.getMessage());
            paletteAbgr = buildFallbackPurplePalette();
        }
    }

    /**
     * Builds the default opaque Ender-purple color palette used if {@code psychosis_palette.png} is missing.
     */
    private static int[] buildFallbackPurplePalette() {
        int[] colors = new int[16];
        for (int i = 0; i < colors.length; i++) {
            int shade = (i * 190) / (colors.length - 1);
            int r = Math.min(255, 55 + (int) (shade * 0.95F));
            int g = Math.min(255, 10 + (int) (shade * 0.45F));
            int b = Math.min(255, 90 + (int) (shade * 1.05F));
            colors[i] = 0xFF000000 | (b << 16) | (g << 8) | r;
        }
        return colors;
    }

    /**
     * Updates the looping psychosis sound and regenerates the animated border texture
     * once per client tick while psychosis is active.
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            activeSound = null;
            return;
        }
        if (mc.isPaused()) {
            return;
        }

        float intensity = PsychosisManager.getIntensity(player);
        if (intensity <= MIN_ACTIVE_INTENSITY) {
            return;
        }

        ensureLoopSound(mc, player);

        // Visual overlay is strictly first-person
        if (mc.gameRenderer.getMainCamera().isDetached()) {
            return;
        }

        ensureNoiseTexture(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        updateNoiseFrame(intensity);
    }

    /**
     * Applies calmer, comfortable camera shake to yaw, pitch, and roll during psychosis
     * (while third-person model head trembling in {@code HumanoidModelMixin} remains intense).
     */
    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }

        float intensity = PsychosisManager.getIntensity(player);
        if (intensity <= MIN_ACTIVE_INTENSITY) {
            return;
        }

        float strength = intensity * intensity;
        double time = (player.tickCount + event.getPartialTick()) * 2.4D;

        event.setYaw(event.getYaw() + (float) (Math.sin(time * 1.9D) * 0.85D * strength));
        event.setPitch(event.getPitch() + (float) (Math.cos(time * 2.3D) * 0.70D * strength));
        event.setRoll(event.getRoll() + (float) (Math.sin(time * 3.1D) * 0.95D * strength));
    }

    /**
     * Applies a subtle camera FOV pull-in as psychosis intensity builds, creating a gentle tunnel-vision focus.
     */
    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }

        float intensity = PsychosisManager.getIntensity(player);
        if (intensity <= MIN_ACTIVE_INTENSITY) {
            return;
        }

        double pullIn = intensity * (0.4D + 0.6D * intensity) * MAX_FOV_PULL_IN;
        event.setFOV(event.getFOV() * (1.0D - pullIn));
    }

    /**
     * Draws the animated square-border End-crack overlay strictly in first-person view
     * at exact {@code gridW * CELL_SIZE} by {@code gridH * CELL_SIZE} dimensions to keep cells 1:1 square.
     */
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.VIGNETTE.type()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || mc.screen instanceof RaceSelectionScreen) {
            return;
        }

        // First-person ONLY (also respects third-person & freecam camera mods)
        if (mc.gameRenderer.getMainCamera().isDetached()) {
            return;
        }

        float intensity = PsychosisManager.getIntensity(player);
        if (intensity <= MIN_ACTIVE_INTENSITY || noiseTexture == null) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int drawW = gridW * CELL_SIZE;
        int drawH = gridH * CELL_SIZE;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(PROCEDURAL_NOISE_ID, 0, 0, 0, 0, drawW, drawH, drawW, drawH);
        RenderSystem.disableBlend();
    }

    /**
     * Starts the looping psychosis sound instance if it is not already playing.
     */
    private static void ensureLoopSound(Minecraft mc, LocalPlayer player) {
        if (activeSound == null || activeSound.isStopped() || !mc.getSoundManager().isActive(activeSound)) {
            activeSound = new PsychosisSoundInstance(player);
            mc.getSoundManager().play(activeSound);
        }
    }

    /**
     * Ensures the procedural {@link DynamicTexture} matches the current window aspect ratio
     * so every cell renders as an exact {@code CELL_SIZE x CELL_SIZE} square.
     */
    private static void ensureNoiseTexture(int screenW, int screenH) {
        int targetW = Math.max(1, (screenW + CELL_SIZE - 1) / CELL_SIZE);
        int targetH = Math.max(1, (screenH + CELL_SIZE - 1) / CELL_SIZE);

        if (noiseTexture != null && gridW == targetW && gridH == targetH) {
            return;
        }

        if (noiseTexture != null) {
            Minecraft.getInstance().getTextureManager().release(PROCEDURAL_NOISE_ID);
        }

        gridW = targetW;
        gridH = targetH;
        distFromCenter = new float[gridW * gridH];

        // Precompute square (Chebyshev) distance from screen center [0.0 center .. 1.0 edges]
        for (int y = 0; y < gridH; y++) {
            float ny = ((y + 0.5F) / gridH) * 2.0F - 1.0F;
            int rowOffset = y * gridW;
            for (int x = 0; x < gridW; x++) {
                float nx = ((x + 0.5F) / gridW) * 2.0F - 1.0F;
                distFromCenter[rowOffset + x] = Math.max(Math.abs(nx), Math.abs(ny));
            }
        }

        noiseImage = new NativeImage(gridW, gridH, false);
        noiseTexture = new DynamicTexture(noiseImage);
        Minecraft.getInstance().getTextureManager().register(PROCEDURAL_NOISE_ID, noiseTexture);
    }

    /**
     * Renders a calm, vanilla-styled living End-crack pattern along the screen border
     * using exact colors and alpha from {@code psychosis_palette.png}.
     */
    private static void updateNoiseFrame(float intensity) {
        patternTime += 0.03F + (intensity * 0.04F);
        float time = patternTime;

        float threshold = 1.0F - (intensity * MAX_INWARD_REACH);
        int[] palette = paletteAbgr;
        int paletteLen = palette.length;

        for (int y = 0; y < gridH; y++) {
            int rowOffset = y * gridW;
            float wy = y * WAVE_SCALE;
            float sinWy = Mth.sin(wy * 0.7F + time);

            for (int x = 0; x < gridW; x++) {
                float dist = distFromCenter[rowOffset + x];
                if (dist < threshold) {
                    noiseImage.setPixelRGBA(x, y, 0x00000000);
                    continue;
                }

                float t = Mth.clamp((dist - threshold) / BORDER_BAND_WIDTH, 0.0F, 1.0F);
                float fill = t * t * (3.0F - 2.0F * t);

                // Simple, clean wave interference for soft organic End fractures
                float wx = x * WAVE_SCALE;
                float wave = Mth.sin(wx + sinWy) * Mth.cos(wy + Mth.cos(wx * 0.7F - time));
                float crack = 1.0F - Math.abs(wave);

                if (fill < 1.0F && crack < (1.0F - fill)) {
                    noiseImage.setPixelRGBA(x, y, 0x00000000);
                    continue;
                }

                // Calm color flow from palette along the cracks and border depth
                float colorPos = Mth.clamp(fill * 0.65F + crack * 0.35F, 0.0F, 0.999F);
                int colorIdx = (int) (colorPos * paletteLen);
                noiseImage.setPixelRGBA(x, y, palette[colorIdx]);
            }
        }

        noiseTexture.upload();
    }
}