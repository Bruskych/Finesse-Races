package org.bruskych.finesse_races.core;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Central Forge configuration holder for Finesse Races.
 * Stores cleanly formatted TOML files inside {@code config/finesse_races/}.
 */
public final class FRConfig {

    // Visual divider used above each config entry for readability in TOML files
    private static final String DIVIDER = "──────────────────────────────────────────────────────────────────────";

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        Pair<Common, ForgeConfigSpec> commonSpecPair = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON_SPEC = commonSpecPair.getRight();
        COMMON = commonSpecPair.getLeft();

        Pair<Client, ForgeConfigSpec> clientSpecPair = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT_SPEC = clientSpecPair.getRight();
        CLIENT = clientSpecPair.getLeft();
    }

    /**
     * Prevents instantiation of this static configuration holder.
     */
    private FRConfig() {
    }

    /**
     * Wraps a config option's description with a clean top divider line and downward pointer,
     * producing a Cold Sweat-style readable TOML layout.
     */
    private static ForgeConfigSpec.Builder styledComment(ForgeConfigSpec.Builder builder, String... lines) {
        String[] formatted = new String[lines.length + 2];
        formatted[0] = DIVIDER;
        for (int i = 0; i < lines.length; i++) {
            formatted[i + 1] = " " + lines[i];
        }
        formatted[formatted.length - 1] = " ⌄";
        return builder.comment(formatted);
    }

    /**
     * Common gameplay configuration shared between client and server
     * ({@code config/finesse_races/common.toml}).
     */
    public static final class Common {

        public final ForgeConfigSpec.BooleanValue enableTelemetry;
        public final ForgeConfigSpec.BooleanValue fixVanillaMiningFatigue;
        public final ForgeConfigSpec.BooleanValue allowCustomPlayerSkins;

        /**
         * Registers all common gameplay, telemetry, and vanilla bugfix options.
         */
        public Common(ForgeConfigSpec.Builder builder) {
            builder.push("Telemetry");

            enableTelemetry = styledComment(builder,
                    "Sends anonymous gameplay data (race selection, deaths, progression) to help balance races.",
                    "No personal data or raw UUIDs are collected."
            ).define("Enable Telemetry", true);

            builder.pop();

            builder.push("Fixes");

            fixVanillaMiningFatigue = styledComment(builder,
                    "Fixes vanilla bug MC-279819 where Mining Fatigue III+ slows mining 10x more than intended",
                    "(0.0027 instead of 0.027), replacing it with Math.pow(0.3, level).",
                    "Only needed for Minecraft versions prior to 26.3."
            ).define("Fix Mining Fatigue", true);

            builder.pop();

            builder.push("Skins");

            allowCustomPlayerSkins = styledComment(builder,
                    "Allows players to upload personal custom race skins from finesse_races/skins/",
                    "so everyone in multiplayer can see their individually drawn limbs and emissives."
            ).define("Allow Custom Player Skins", true);

            builder.pop();
        }
    }

    /**
     * Client-only visual and interface configuration
     * ({@code config/finesse_races/client.toml}).
     */
    public static final class Client {

        public final ForgeConfigSpec.IntValue previewNightOverlayInset;

        /**
         * Registers client-side visual, HUD, particle, and VFX options.
         */
        public Client(ForgeConfigSpec.Builder builder) {
            builder.push("Race Selection Screen");

            previewNightOverlayInset = styledComment(builder,
                    "Inset (in GUI pixels) between the outer edge of the 3D race preview box and the",
                    "dark night-mode overlay. Default is 1 (keeps a 1px outer frame border untinted).",
                    "Increase this value if your resource pack uses a thicker preview border."
            ).defineInRange("Night Overlay Border Inset", 1, 0, 16);

            builder.pop();

            builder.push("Visuals");
            // TODO: Add toggles for race particles, first-person visibility, and afterimage VFX here
            builder.pop();
        }
    }
}