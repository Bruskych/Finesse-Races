package org.bruskych.finesse_races.common.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import org.bruskych.finesse_races.core.FinesseRaces;

/**
 * Communication channel registration (The class acts as a post office).
 */
public class FRNetwork {
    private static SimpleChannel INSTANCE;
    private static int packetId = 0;
    public static final String NETWORK_PROTOCOL = "FR1";

    /**
     * Returns the next unique packet ID.
     */
    private static int id() {
        return packetId++;
    }

    /**
     * Sends a packet from the server to all connected players.
     */
    public static <MSG> void sendToAll(MSG message) {
        INSTANCE.send(PacketDistributor.ALL.noArg(), message);
    }

    /**
     * Sends a packet to the given player and to all nearby players who can currently see them.
     * Avoids wasting network traffic on players in other dimensions or far away.
     */
    public static <MSG> void sendToTrackingAndSelf(MSG message, ServerPlayer player) {
        INSTANCE.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), message);
    }

    /**
     * Creates the network channel and registers all mod packets.
     */
    public static void register() {
        SimpleChannel net = NetworkRegistry.ChannelBuilder
                .named(ResourceLocation.fromNamespaceAndPath(FinesseRaces.MOD_ID, "messages"))
                .networkProtocolVersion(() -> NETWORK_PROTOCOL)
                .clientAcceptedVersions(NETWORK_PROTOCOL::equals)
                .serverAcceptedVersions(NETWORK_PROTOCOL::equals)
                .simpleChannel();
        INSTANCE = net;
        net.messageBuilder(RaceSelectionC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(RaceSelectionC2SPacket::decode)
                .encoder(RaceSelectionC2SPacket::encode)
                .consumerMainThread(RaceSelectionC2SPacket::handle)
                .add();
        net.messageBuilder(OpenRaceScreenS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(OpenRaceScreenS2CPacket::decode)
                .encoder(OpenRaceScreenS2CPacket::encode)
                .consumerMainThread(OpenRaceScreenS2CPacket::handle)
                .add();
        net.messageBuilder(SyncStarterKitsS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SyncStarterKitsS2CPacket::decode)
                .encoder(SyncStarterKitsS2CPacket::encode)
                .consumerMainThread(SyncStarterKitsS2CPacket::handle)
                .add();
        net.messageBuilder(SyncPlayerRaceS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SyncPlayerRaceS2CPacket::decode)
                .encoder(SyncPlayerRaceS2CPacket::encode)
                .consumerMainThread(SyncPlayerRaceS2CPacket::handle)
                .add();
        net.messageBuilder(SyncRegenReserveS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SyncRegenReserveS2CPacket::decode)
                .encoder(SyncRegenReserveS2CPacket::encode)
                .consumerMainThread(SyncRegenReserveS2CPacket::handle)
                .add();
        net.messageBuilder(TriggerRaceVfxS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(TriggerRaceVfxS2CPacket::decode)
                .encoder(TriggerRaceVfxS2CPacket::encode)
                .consumerMainThread(TriggerRaceVfxS2CPacket::handle)
                .add();
        net.messageBuilder(RequestStandingSleepC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(RequestStandingSleepC2SPacket::decode)
                .encoder(RequestStandingSleepC2SPacket::encode)
                .consumerMainThread(RequestStandingSleepC2SPacket::handle)
                .add();
        net.messageBuilder(UploadCustomSkinsC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(UploadCustomSkinsC2SPacket::decode)
                .encoder(UploadCustomSkinsC2SPacket::encode)
                .consumerMainThread(UploadCustomSkinsC2SPacket::handle)
                .add();
        net.messageBuilder(SyncCustomSkinsS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SyncCustomSkinsS2CPacket::decode)
                .encoder(SyncCustomSkinsS2CPacket::encode)
                .consumerMainThread(SyncCustomSkinsS2CPacket::handle)
                .add();
        net.messageBuilder(StopStandingSleepC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(StopStandingSleepC2SPacket::decode)
                .encoder(StopStandingSleepC2SPacket::encode)
                .consumerMainThread(StopStandingSleepC2SPacket::handle)
                .add();
        net.messageBuilder(SyncStandingSleepS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SyncStandingSleepS2CPacket::decode)
                .encoder(SyncStandingSleepS2CPacket::encode)
                .consumerMainThread(SyncStandingSleepS2CPacket::handle)
                .add();
        net.messageBuilder(SyncPsychosisS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SyncPsychosisS2CPacket::decode)
                .encoder(SyncPsychosisS2CPacket::encode)
                .consumerMainThread(SyncPsychosisS2CPacket::handle)
                .add();
    }

    /**
     * Sends a packet from the client to the server.
     */
    public static <MSG> void sendToServer(MSG message) {
        INSTANCE.sendToServer(message);
    }

    /**
     * Sends a packet from the server to a specific player.
     */
    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
