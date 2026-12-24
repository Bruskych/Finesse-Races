package org.bruskych.finesse_races.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import org.bruskych.finesse_races.client.network.ClientPacketHandler;
import org.bruskych.finesse_races.common.network.core.IFinessePacket;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server-to-client packet syncing a player's current psychosis intensity {@code [0.0, 1.0]}
 * for camera shake, head trembling, and first-person white noise rendering.
 */
public class SyncPsychosisS2CPacket implements IFinessePacket {

    private final UUID playerUUID;
    private final float intensity;

    /**
     * Creates a psychosis intensity sync packet.
     */
    public SyncPsychosisS2CPacket(UUID playerUUID, float intensity) {
        this.playerUUID = playerUUID;
        this.intensity = intensity;
    }

    /**
     * Writes the target UUID and normalized intensity to the network buffer.
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.playerUUID);
        buf.writeFloat(this.intensity);
    }

    /**
     * Reads the target UUID and normalized intensity from the network buffer.
     */
    public static SyncPsychosisS2CPacket decode(FriendlyByteBuf buf) {
        return new SyncPsychosisS2CPacket(buf.readUUID(), buf.readFloat());
    }

    /**
     * Dispatches the synced psychosis intensity safely to the client.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientPacketHandler.handleSyncPsychosis(this.playerUUID, this.intensity)
        ));
        context.setPacketHandled(true);
    }
}