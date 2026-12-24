package org.bruskych.finesse_races.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import org.bruskych.finesse_races.common.network.core.IFinessePacket;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_sleep.StandingSleepManager;

import java.util.function.Supplier;

/**
 * Client-to-server packet sent when a player clicks the standing sleep button in the inventory.
 */
public class RequestStandingSleepC2SPacket implements IFinessePacket {

    /**
     * Creates a new standing sleep request packet.
     */
    public RequestStandingSleepC2SPacket() {
    }

    /**
     * Writes no payload (trigger-only packet).
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
    }

    /**
     * Decodes a new standing sleep request packet.
     */
    public static RequestStandingSleepC2SPacket decode(FriendlyByteBuf buf) {
        return new RequestStandingSleepC2SPacket();
    }

    /**
     * Processes the standing sleep request on the main server thread.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                StandingSleepManager.tryStartStandingSleep(player);
            }
        });
        context.setPacketHandled(true);
    }
}