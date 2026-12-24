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
 * Server-to-client packet synchronizing whether a player is currently in bedless standing sleep.
 */
public class SyncStandingSleepS2CPacket implements IFinessePacket {

    private final UUID playerUUID;
    private final boolean sleeping;

    /**
     * Creates a standing-sleep state sync packet for the given player.
     */
    public SyncStandingSleepS2CPacket(UUID playerUUID, boolean sleeping) {
        this.playerUUID = playerUUID;
        this.sleeping = sleeping;
    }

    /**
     * Writes the target player UUID and sleeping flag to the network buffer.
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.playerUUID);
        buf.writeBoolean(this.sleeping);
    }

    /**
     * Reads the target player UUID and sleeping flag from the network buffer.
     */
    public static SyncStandingSleepS2CPacket decode(FriendlyByteBuf buf) {
        return new SyncStandingSleepS2CPacket(buf.readUUID(), buf.readBoolean());
    }

    /**
     * Dispatches the synced sleep state safely on the client.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientPacketHandler.handleSyncStandingSleep(this.playerUUID, this.sleeping)
        ));
        context.setPacketHandled(true);
    }
}