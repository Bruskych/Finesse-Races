package org.bruskych.finesse_races.common.skins;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Validates custom race skin keys and raw PNG payloads on both client and dedicated server
 * without relying on client-only classes or AWT.
 */
public final class CustomSkinValidator {

    // Maximum allowed size of a single PNG file (32 KB; typical 64x64 skin is 1-3 KB)
    public static final int MAX_FILE_BYTES = 32 * 1024;
    // Maximum allowed PNG resolution (supports 64x64 limbs and future 128x128 wings/horns)
    public static final int MAX_DIMENSION = 128;
    // Maximum number of part textures (including *_e emissives) a single player can upload
    public static final int MAX_PARTS_PER_PLAYER = 16;
    // Maximum combined payload size per player upload (256 KB)
    public static final int MAX_TOTAL_BYTES = 256 * 1024;

    // Standard 8-byte PNG file signature
    private static final byte[] PNG_SIGNATURE = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    // Strict key format "<race_id>/<part_name>" to prevent path traversal or invalid ResourceLocations
    private static final Pattern VALID_KEY = Pattern.compile("^[a-z0-9_]{1,32}/[a-z0-9_]{1,32}$");

    /**
     * Prevents instantiation of this static utility class.
     */
    private CustomSkinValidator() {
    }

    /**
     * Checks whether a skin map key follows the strict {@code raceId/partName} format.
     */
    public static boolean isValidKey(String key) {
        return key != null && VALID_KEY.matcher(key).matches();
    }

    /**
     * Validates that raw bytes represent a genuine PNG within size and resolution limits
     * by inspecting the PNG signature and IHDR chunk header directly.
     */
    public static boolean isValidPng(byte[] data) {
        // Minimum PNG with IHDR dimensions is 24 bytes
        if (data == null || data.length < 24 || data.length > MAX_FILE_BYTES) {
            return false;
        }

        // Verify 8-byte PNG signature
        for (int i = 0; i < PNG_SIGNATURE.length; i++) {
            if (data[i] != PNG_SIGNATURE[i]) {
                return false;
            }
        }

        // Verify IHDR chunk marker at bytes 12..15
        if (data[12] != 'I' || data[13] != 'H' || data[14] != 'D' || data[15] != 'R') {
            return false;
        }

        // Read big-endian width (bytes 16..19) and height (bytes 20..23)
        int width = readBigEndianInt(data, 16);
        int height = readBigEndianInt(data, 20);
        return width >= 1 && width <= MAX_DIMENSION && height >= 1 && height <= MAX_DIMENSION;
    }

    /**
     * Validates an entire skin bundle map for count, total byte budget, keys, and PNG headers.
     */
    public static boolean isValidBundle(Map<String, byte[]> skins) {
        if (skins == null || skins.size() > MAX_PARTS_PER_PLAYER) {
            return false;
        }

        int totalBytes = 0;
        for (Map.Entry<String, byte[]> entry : skins.entrySet()) {
            if (!isValidKey(entry.getKey())) {
                return false;
            }
            byte[] bytes = entry.getValue();
            if (!isValidPng(bytes)) {
                return false;
            }
            totalBytes += bytes.length;
            if (totalBytes > MAX_TOTAL_BYTES) {
                return false;
            }
        }
        return true;
    }

    /**
     * Reads a 32-bit big-endian integer from a byte array at the given offset.
     */
    private static int readBigEndianInt(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24)
                | ((data[offset + 1] & 0xFF) << 16)
                | ((data[offset + 2] & 0xFF) << 8)
                | (data[offset + 3] & 0xFF);
    }
}