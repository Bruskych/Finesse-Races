package org.bruskych.finesse_races.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import org.bruskych.finesse_races.common.network.core.IFinessePacket;
import org.bruskych.finesse_races.gameplay.abilities.core.ender_sleep.StandingSleepManager;

import java.util.function.Supplier;

/**
 * Client-to-server packet sent when the player clicks "Wake Up" or presses ESC on {@code StandingSleepScreen}.
 */
public class StopStandingSleepC2SPacket implements IFinessePacket {

    /**
     * Creates a new wake-up request packet.
     */
    public StopStandingSleepC2SPacket() {
    }

    /**
     * Writes no payload (trigger-only packet).
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
    }

    /**
     * Decodes a new wake-up request packet.
     */
    public static StopStandingSleepC2SPacket decode(FriendlyByteBuf buf) {
        return new StopStandingSleepC2SPacket();
    }

    /**
     * Ends standing sleep for the sender on the main server thread.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                StandingSleepManager.stopStandingSleep(player);
            }
        });
        context.setPacketHandled(true);
    }
}