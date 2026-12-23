package org.bruskych.finesse_races.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import org.bruskych.finesse_races.client.network.ClientPacketHandler;
import org.bruskych.finesse_races.common.network.core.IFinessePacket;
import org.bruskych.finesse_races.gameplay.races.vfx.VfxTrigger;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Universal server-to-client packet that triggers a race visual effect at an exact world position and rotation.
 */
public class TriggerRaceVfxS2CPacket implements IFinessePacket {

    private final UUID playerUUID;
    private final VfxTrigger trigger;
    private final double x, y, z;
    private final float bodyYaw, headYaw, headPitch;

    /**
     * Creates a VFX trigger packet capturing the player's position and orientation.
     */
    public TriggerRaceVfxS2CPacket(
            UUID playerUUID,
            VfxTrigger trigger,
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch
    ) {
        this.playerUUID = playerUUID;
        this.trigger = trigger;
        this.x = x;
        this.y = y;
        this.z = z;
        this.bodyYaw = bodyYaw;
        this.headYaw = headYaw;
        this.headPitch = headPitch;
    }

    /**
     * Writes the VFX trigger data to the network buffer.
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.playerUUID);
        buf.writeEnum(this.trigger);
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
        buf.writeFloat(this.bodyYaw);
        buf.writeFloat(this.headYaw);
        buf.writeFloat(this.headPitch);
    }

    /**
     * Reads the VFX trigger data from the network buffer.
     */
    public static TriggerRaceVfxS2CPacket decode(FriendlyByteBuf buf) {
        return new TriggerRaceVfxS2CPacket(
                buf.readUUID(),
                buf.readEnum(VfxTrigger.class),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat()
        );
    }

    /**
     * Dispatches the VFX trigger on the client main thread.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        ClientPacketHandler.handleTriggerRaceVfx(
                                this.playerUUID, this.trigger,
                                this.x, this.y, this.z,
                                this.bodyYaw, this.headYaw, this.headPitch
                        )
                )
        );
        context.setPacketHandled(true);
    }
}