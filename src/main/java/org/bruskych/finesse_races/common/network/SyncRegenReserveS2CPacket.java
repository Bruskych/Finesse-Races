package org.bruskych.finesse_races.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import org.bruskych.finesse_races.client.network.ClientPacketHandler;
import org.bruskych.finesse_races.common.network.core.IFinessePacket;

import java.util.function.Supplier;

/**
 * Synchronizes the local player's regeneration reserve and max capacity from server to client.
 */
public class SyncRegenReserveS2CPacket implements IFinessePacket {

    private final float reserve;
    private final float maxReserve;

    /**
     * Creates a packet carrying the updated reserve values.
     */
    public SyncRegenReserveS2CPacket(float reserve, float maxReserve) {
        this.reserve = reserve;
        this.maxReserve = maxReserve;
    }

    /**
     * Writes the reserve and maximum capacity to the network buffer.
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeFloat(this.reserve);
        buf.writeFloat(this.maxReserve);
    }

    /**
     * Reads the reserve and maximum capacity from the network buffer.
     */
    public static SyncRegenReserveS2CPacket decode(FriendlyByteBuf buf) {
        return new SyncRegenReserveS2CPacket(buf.readFloat(), buf.readFloat());
    }

    /**
     * Updates the client-side reserve cache on the main client thread.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () ->
                        () -> ClientPacketHandler.handleSyncRegenReserve(this.reserve, this.maxReserve)
                )
        );
        context.setPacketHandled(true);
    }
}