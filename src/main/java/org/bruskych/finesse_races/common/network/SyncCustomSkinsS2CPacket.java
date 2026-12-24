package org.bruskych.finesse_races.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import org.bruskych.finesse_races.client.network.ClientPacketHandler;
import org.bruskych.finesse_races.common.network.core.IFinessePacket;
import org.bruskych.finesse_races.common.skins.CustomSkinValidator;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server-to-client packet syncing a player's custom race skin textures
 * so other players in multiplayer render their individual drawn skins.
 */
public class SyncCustomSkinsS2CPacket implements IFinessePacket {

    private final UUID playerUUID;
    private final Map<String, byte[]> skins;

    /**
     * Creates a sync packet for the target player's custom skin map.
     */
    public SyncCustomSkinsS2CPacket(UUID playerUUID, Map<String, byte[]> skins) {
        this.playerUUID = playerUUID;
        this.skins = skins;
    }

    /**
     * Serializes the target UUID and skin map into the network buffer.
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.playerUUID);
        buf.writeVarInt(this.skins.size());
        for (Map.Entry<String, byte[]> entry : this.skins.entrySet()) {
            buf.writeUtf(entry.getKey(), 64);
            buf.writeByteArray(entry.getValue());
        }
    }

    /**
     * Deserializes the target UUID and bounded skin map from the network buffer.
     */
    public static SyncCustomSkinsS2CPacket decode(FriendlyByteBuf buf) {
        UUID uuid = buf.readUUID();
        int count = Math.min(buf.readVarInt(), CustomSkinValidator.MAX_PARTS_PER_PLAYER);
        Map<String, byte[]> map = new HashMap<>(count);
        for (int i = 0; i < count; i++) {
            String key = buf.readUtf(64);
            byte[] data = buf.readByteArray(CustomSkinValidator.MAX_FILE_BYTES);
            map.put(key, data);
        }
        return new SyncCustomSkinsS2CPacket(uuid, map);
    }

    /**
     * Dispatches the received custom skins safely to the client packet handler.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientPacketHandler.handleSyncCustomSkins(this.playerUUID, this.skins)
        ));
        context.setPacketHandled(true);
    }
}