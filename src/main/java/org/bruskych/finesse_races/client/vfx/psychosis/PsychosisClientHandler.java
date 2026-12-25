package org.bruskych.finesse_races.client.vfx.psychosis;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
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
 * Client-side visual effects for Enderian Psychosis: calm camera shake and a
 * procedurally animated oval corner-to-center static overlay with perfectly square cells
 * whose colors are sampled from {@code assets/finesse_races/textures/vfx/psychosis_palette.png}.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PsychosisClientHandler {

    private static final Logger LOGGER = LogUtils.getLogger();

    // Fixed GUI pixel size per static cell -> guarantees 1:1 square cells on any aspect ratio
    private static final int CELL_SIZE = 4;

    // Maximum peak opacity (vivid static while still keeping the target visible)
    private static final float MAX_NOISE_ALPHA = 0.62F;

    // Subtle camera FOV pull-in at peak psychosis intensity (8% zoom)
    private static final double MAX_FOV_PULL_IN = 0.08D;

    private static final RandomSource NOISE_RANDOM = RandomSource.create();
    private static final ResourceLocation PALETTE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            FinesseRaces.MOD_ID, "textures/vfx/psychosis_palette.png"
    );
    private static final ResourceLocation PROCEDURAL_NOISE_ID = ResourceLocation.fromNamespaceAndPath(
            FinesseRaces.MOD_ID, "dynamic/psychosis_noise"
    );

    // Active palette of RGB colors (0x00BBGGRR in NativeImage ABGR order) sampled from psychosis_palette.png
    private static int[] paletteBgr = buildFallbackPurplePalette();

    private static int gridW = 0;
    private static int gridH = 0;
    private static float[] distFromCenter = new float[0];
    private static DynamicTexture noiseTexture;
    private static NativeImage noiseImage;
    private static PsychosisSoundInstance activeSound;

    /**
     * Prevents instantiation of this client event subscriber.
     */
    private PsychosisClientHandler() {
    }

    /**
     * Builds the default Ender-purple color palette used if {@code psychosis_palette.png} is missing.
     */
    private static int[] buildFallbackPurplePalette() {
        int[] colors = new int[16];
        for (int i = 0; i < colors.length; i++) {
            int shade = (i * 190) / (colors.length - 1);
            int r = Math.min(255, 55 + (int) (shade * 0.95F));
            int g = Math.min(255, 10 + (int) (shade * 0.45F));
            int b = Math.min(255, 90 + (int) (shade * 1.05F));
            colors[i] = (b << 16) | (g << 8) | r;
        }
        return colors;
    }

    /**
     * Reloads the noise color palette from {@code assets/finesse_races/textures/vfx/psychosis_palette.png}
     * on startup and whenever resource packs are reloaded (F3 + T).
     */
    public static void reloadPalette(ResourceManager resourceManager) {
        Optional<Resource> resourceOpt = resourceManager.getResource(PALETTE_TEXTURE);
        if (resourceOpt.isEmpty()) {
            paletteBgr = buildFallbackPurplePalette();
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
                    int alpha = (abgr >>> 24) & 0xFF;
                    // Ignore fully transparent pixels so artists can leave empty space in the PNG
                    if (alpha > 16) {
                        temp[count++] = abgr & 0x00FFFFFF;
                    }
                }
            }

            if (count > 0) {
                int[] sampled = new int[count];
                System.arraycopy(temp, 0, sampled, 0, count);
                paletteBgr = sampled;
            } else {
                paletteBgr = buildFallbackPurplePalette();
            }
        } catch (IOException e) {
            LOGGER.warn("[Finesse Races] Failed to read psychosis palette '{}': {}", PALETTE_TEXTURE, e.getMessage());
            paletteBgr = buildFallbackPurplePalette();
        }
    }

    /**
     * Ensures the procedural {@link DynamicTexture} matches the current window aspect ratio
     * so every static cell renders as an exact {@code CELL_SIZE x CELL_SIZE} square.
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

        // Precompute oval (Euclidean) distance from screen center [0.0 center .. ~1.414 corner]
        for (int y = 0; y < gridH; y++) {
            float ny = ((y + 0.5F) / gridH) * 2.0F - 1.0F;
            int rowOffset = y * gridW;
            for (int x = 0; x < gridW; x++) {
                float nx = ((x + 0.5F) / gridW) * 2.0F - 1.0F;
                distFromCenter[rowOffset + x] = (float) Math.sqrt(nx * nx + ny * ny);
            }
        }

        noiseImage = new NativeImage(gridW, gridH, false);
        noiseTexture = new DynamicTexture(noiseImage);
        Minecraft.getInstance().getTextureManager().register(PROCEDURAL_NOISE_ID, noiseTexture);
    }

    /**
     * Updates the looping psychosis sound and regenerates the animated oval static texture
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
        if (intensity <= 0.01F) {
            return;
        }

        // Start the looping sound once while psychosis is active
        if (activeSound == null || activeSound.isStopped() || !mc.getSoundManager().isActive(activeSound)) {
            activeSound = new PsychosisSoundInstance(player);
            mc.getSoundManager().play(activeSound);
        }

        // Visual static overlay is strictly first-person
        if (mc.gameRenderer.getMainCamera().isDetached()) {
            return;
        }

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        ensureNoiseTexture(screenW, screenH);
        updateNoiseFrame(intensity);
    }

    /**
     * Fills the square-cell grid with colors sampled from {@code psychosis_palette.png},
     * expanding organically in an oval from the four corners toward the screen center.
     */
    private static void updateNoiseFrame(float intensity) {
        // Oval threshold moves from corners (~1.42) inward to center (0.0)
        float threshold = 1.42F * (1.0F - intensity);
        float baseAlpha = Mth.clamp(intensity * intensity * 0.35F + intensity * 0.65F, 0.0F, 1.0F) * MAX_NOISE_ALPHA;
        int[] palette = paletteBgr;
        int paletteLen = palette.length;

        for (int y = 0; y < gridH; y++) {
            int rowOffset = y * gridW;
            for (int x = 0; x < gridW; x++) {
                // Organic ragged frontier so scattered squares creep inward from corners
                float dist = distFromCenter[rowOffset + x] + NOISE_RANDOM.nextFloat() * 0.28F;
                if (dist < threshold) {
                    noiseImage.setPixelRGBA(x, y, 0x00000000);
                    continue;
                }

                float edgeBlend = Mth.clamp((dist - threshold) / 0.32F, 0.0F, 1.0F);
                int alpha = (int) (edgeBlend * baseAlpha * (0.65F + NOISE_RANDOM.nextFloat() * 0.35F) * 255.0F);
                if (alpha <= 2) {
                    noiseImage.setPixelRGBA(x, y, 0x00000000);
                    continue;
                }

                int bgr = palette[NOISE_RANDOM.nextInt(paletteLen)];
                noiseImage.setPixelRGBA(x, y, (alpha << 24) | bgr);
            }
        }

        noiseTexture.upload();
    }

    /**
     * Applies calmer, comfortable camera shake to yaw, pitch, and roll during psychosis
     * (while third-person model head trembling in {@code HumanoidModelMixin} remains intense).
     */
    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }

        float intensity = PsychosisManager.getIntensity(player);
        if (intensity <= 0.01F) {
            return;
        }

        float strength = intensity * intensity;
        double time = (player.tickCount + event.getPartialTick()) * 2.4D;

        float yawJitter = (float) (Math.sin(time * 1.9D) * 0.85D * strength);
        float pitchJitter = (float) (Math.cos(time * 2.3D) * 0.70D * strength);
        float rollJitter = (float) (Math.sin(time * 3.1D) * 0.95D * strength);

        event.setYaw(event.getYaw() + yawJitter);
        event.setPitch(event.getPitch() + pitchJitter);
        event.setRoll(event.getRoll() + rollJitter);
    }

    /**
     * Applies a subtle camera FOV pull-in as psychosis intensity builds, creating a gentle tunnel-vision focus.
     */
    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }

        float intensity = PsychosisManager.getIntensity(player);
        if (intensity <= 0.01F) {
            return;
        }

        // Smooth pull-in curve (starts gently and tightens toward peak intensity)
        double pullIn = intensity * (0.4D + 0.6D * intensity) * MAX_FOV_PULL_IN;
        event.setFOV(event.getFOV() * (1.0D - pullIn));
    }

    /**
     * Draws the animated oval static overlay strictly in first-person view
     * at exact {@code gridW * CELL_SIZE} by {@code gridH * CELL_SIZE} dimensions to keep cells 1:1 square.
     */
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.VIGNETTE.type()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || mc.screen instanceof RaceSelectionScreen) {
            return;
        }

        // First-person ONLY (also respects third-person & freecam camera mods)
        if (mc.gameRenderer.getMainCamera().isDetached()) {
            return;
        }

        float intensity = PsychosisManager.getIntensity(player);
        if (intensity <= 0.01F || noiseTexture == null) {
            return;
        }

        int drawW = gridW * CELL_SIZE;
        int drawH = gridH * CELL_SIZE;

        GuiGraphics graphics = event.getGuiGraphics();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(PROCEDURAL_NOISE_ID, 0, 0, 0, 0, drawW, drawH, drawW, drawH);
        RenderSystem.disableBlend();
    }
}