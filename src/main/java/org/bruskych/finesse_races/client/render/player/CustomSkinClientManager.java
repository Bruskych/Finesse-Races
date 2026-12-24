package org.bruskych.finesse_races.client.render.player;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.UploadCustomSkinsC2SPacket;
import org.bruskych.finesse_races.common.skins.CustomSkinValidator;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Manages the local {@code finesse_races/skins/} folder, auto-exports template PNGs into
 * {@code _templates/}, uploads the local player's custom skins to the server, and maintains
 * client-side {@link DynamicTexture} instances for all players in multiplayer.
 */
public final class CustomSkinClientManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path SKINS_ROOT = FMLPaths.GAMEDIR.get().resolve("finesse_races").resolve("skins");
    private static final Path TEMPLATES_DIR = SKINS_ROOT.resolve("_templates");
    private static final String TEMPLATE_RESOURCE_PREFIX = "textures/entity/race/";

    // Maps player UUID -> ("raceId/partName" -> registered DynamicTexture ResourceLocation)
    private static final Map<UUID, Map<String, ResourceLocation>> DYNAMIC_TEXTURES = new HashMap<>();

    /**
     * Prevents instantiation of this client-only static manager.
     */
    private CustomSkinClientManager() {
    }

    /**
     * Creates the {@code finesse_races/skins/} directory structure, writes {@code README.txt},
     * creates empty working folders for every race, and refreshes template PNGs inside {@code _templates/}.
     */
    public static void ensureDirectoriesAndExportTemplates(ResourceManager resourceManager) {
        try {
            Files.createDirectories(SKINS_ROOT);
            Files.createDirectories(TEMPLATES_DIR);

            // Create an empty working folder for every registered race
            for (AbstractRace race : RaceManager.getAllRaces()) {
                Files.createDirectories(SKINS_ROOT.resolve(race.getId()));
            }

            writeReadmeIfMissing();

            // Export all mod default/*.png textures into _templates/<race_id>/<part>.png
            Map<ResourceLocation, Resource> found = resourceManager.listResources(
                    "textures/entity/race",
                    loc -> FinesseRaces.MOD_ID.equals(loc.getNamespace())
                            && loc.getPath().contains("/default/")
                            && loc.getPath().endsWith(".png")
            );

            for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
                String path = entry.getKey().getPath();
                // Extract "<race_id>" and "<filename>.png" from "textures/entity/race/<race_id>/default/<file>.png"
                String relative = path.substring(TEMPLATE_RESOURCE_PREFIX.length());
                int defaultIdx = relative.indexOf("/default/");
                if (defaultIdx <= 0) {
                    continue;
                }
                String raceId = relative.substring(0, defaultIdx);
                String fileName = relative.substring(defaultIdx + "/default/".length());
                if (fileName.contains("/")) {
                    continue;
                }

                Path targetDir = TEMPLATES_DIR.resolve(raceId);
                Files.createDirectories(targetDir);
                try (InputStream in = entry.getValue().open()) {
                    Files.copy(in, targetDir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("[Finesse Races] Failed to initialize custom skins folder or export templates: {}", e.getMessage());
        }
    }

    /**
     * Scans the local player's working folders in {@code finesse_races/skins/<race_id>/}
     * and uploads all valid custom PNGs to the server if currently connected to a world.
     */
    public static void uploadLocalSkinsIfConnected() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return;
        }

        Map<String, byte[]> bundle = readLocalSkinsFromDisk();
        FRNetwork.sendToServer(new UploadCustomSkinsC2SPacket(bundle));
    }

    /**
     * Reads and validates all custom PNGs from {@code finesse_races/skins/<race_id>/*.png}
     * (ignoring {@code _templates/}).
     */
    private static Map<String, byte[]> readLocalSkinsFromDisk() {
        Map<String, byte[]> result = new HashMap<>();
        if (!Files.isDirectory(SKINS_ROOT)) {
            return result;
        }

        int totalBytes = 0;

        for (AbstractRace race : RaceManager.getAllRaces()) {
            Path raceDir = SKINS_ROOT.resolve(race.getId());
            if (!Files.isDirectory(raceDir)) {
                continue;
            }

            try (Stream<Path> files = Files.list(raceDir)) {
                for (Path file : (Iterable<Path>) files::iterator) {
                    if (!Files.isRegularFile(file)) {
                        continue;
                    }
                    String fileName = file.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (!fileName.endsWith(".png")) {
                        continue;
                    }

                    String partName = fileName.substring(0, fileName.length() - 4);
                    String key = race.getId() + "/" + partName;
                    if (!CustomSkinValidator.isValidKey(key)) {
                        LOGGER.warn("[Finesse Races] Skipping custom skin with invalid name: {}", fileName);
                        continue;
                    }

                    if (result.size() >= CustomSkinValidator.MAX_PARTS_PER_PLAYER) {
                        LOGGER.warn("[Finesse Races] Custom skin limit ({}) reached; ignoring remaining files.", CustomSkinValidator.MAX_PARTS_PER_PLAYER);
                        return result;
                    }

                    byte[] bytes = Files.readAllBytes(file);
                    if (!CustomSkinValidator.isValidPng(bytes)) {
                        LOGGER.warn("[Finesse Races] Skipping invalid or oversized PNG '{}' (max {}x{}, {} KB).",
                                fileName, CustomSkinValidator.MAX_DIMENSION, CustomSkinValidator.MAX_DIMENSION,
                                CustomSkinValidator.MAX_FILE_BYTES / 1024);
                        continue;
                    }

                    if (totalBytes + bytes.length > CustomSkinValidator.MAX_TOTAL_BYTES) {
                        LOGGER.warn("[Finesse Races] Total custom skin size limit reached; skipping '{}'.", fileName);
                        continue;
                    }

                    result.put(key, bytes);
                    totalBytes += bytes.length;
                }
            } catch (IOException e) {
                LOGGER.warn("[Finesse Races] Failed to read custom skins for race '{}': {}", race.getId(), e.getMessage());
            }
        }

        return result;
    }

    /**
     * Registers or replaces all {@link DynamicTexture} entries for a player from synced PNG bytes.
     * Releases previous GPU textures first to prevent VRAM leaks.
     */
    public static void applySyncedSkins(UUID playerUuid, Map<String, byte[]> skins) {
        releasePlayerTextures(playerUuid);

        if (skins == null || skins.isEmpty()) {
            RaceSkinResolver.removePlayer(playerUuid);
            return;
        }

        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        String safeUuid = playerUuid.toString().toLowerCase(Locale.ROOT).replace("-", "");
        Map<String, ResourceLocation> registered = new HashMap<>();

        for (Map.Entry<String, byte[]> entry : skins.entrySet()) {
            String key = entry.getKey();
            byte[] data = entry.getValue();
            if (!CustomSkinValidator.isValidKey(key) || !CustomSkinValidator.isValidPng(data)) {
                continue;
            }

            try (ByteArrayInputStream bais = new ByteArrayInputStream(data)) {
                NativeImage image = NativeImage.read(bais);
                DynamicTexture dynamicTexture = new DynamicTexture(image);
                ResourceLocation location = ResourceLocation.fromNamespaceAndPath(
                        FinesseRaces.MOD_ID,
                        "dynamic/custom_skin/" + safeUuid + "/" + key
                );
                textureManager.register(location, dynamicTexture);
                registered.put(key, location);
            } catch (IOException e) {
                LOGGER.warn("[Finesse Races] Failed to decode synced custom skin '{}' for {}: {}", key, playerUuid, e.getMessage());
            }
        }

        if (!registered.isEmpty()) {
            DYNAMIC_TEXTURES.put(playerUuid, registered);
        }

        // Invalidate RaceSkinResolver cache so the updated skin appears on the next frame
        RaceSkinResolver.removePlayer(playerUuid);
    }

    /**
     * Looks up a player's synced custom texture for the given race and part name (e.g., {@code "arms_wide"} or {@code "arms_wide_e"}).
     */
    public static ResourceLocation getCustomTexture(UUID playerUuid, String raceId, String partName) {
        Map<String, ResourceLocation> playerMap = DYNAMIC_TEXTURES.get(playerUuid);
        if (playerMap == null) {
            return null;
        }
        return playerMap.get(raceId + "/" + partName);
    }

    /**
     * Releases all GPU {@link DynamicTexture} instances belonging to a player who left tracking range.
     */
    public static void releasePlayerTextures(UUID playerUuid) {
        Map<String, ResourceLocation> existing = DYNAMIC_TEXTURES.remove(playerUuid);
        if (existing == null || existing.isEmpty()) {
            return;
        }
        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation location : existing.values()) {
            textureManager.release(location);
        }
    }

    /**
     * Releases all cached custom {@link DynamicTexture} instances on disconnect.
     */
    public static void clearAll() {
        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        for (Map<String, ResourceLocation> playerMap : DYNAMIC_TEXTURES.values()) {
            for (ResourceLocation location : playerMap.values()) {
                textureManager.release(location);
            }
        }
        DYNAMIC_TEXTURES.clear();
    }

    /**
     * Writes a concise player-facing {@code README.txt} inside {@code finesse_races/skins/} if missing.
     */
    private static void writeReadmeIfMissing() throws IOException {
        Path readme = SKINS_ROOT.resolve("README.txt");
        if (Files.exists(readme)) {
            return;
        }
        String text = """
                === Finesse Races — Custom Skins ===

                1. Open "_templates/<race_id>/" to find ready-to-edit PNG templates for any race.
                2. Copy the file you want to edit into "<race_id>/" (for example: "enderian/arms_wide.png").
                3. Draw your custom texture! Optional glowing overlay: add "_e.png" (e.g. "arms_wide_e.png").
                4. Press F3 + T in-game to apply — your custom skin will automatically sync to other players in multiplayer!

                Limits: PNG format, up to 128x128 pixels, max 32 KB per file.
                To revert to the default race texture, simply delete your file from "<race_id>/".
                """;
        Files.writeString(readme, text, StandardCharsets.UTF_8);
    }
}