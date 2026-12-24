package org.bruskych.finesse_races.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import org.bruskych.finesse_races.common.network.core.IFinessePacket;
import org.bruskych.finesse_races.common.skins.CustomSkinServerRegistry;
import org.bruskych.finesse_races.common.skins.CustomSkinValidator;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Client-to-server packet uploading the local player's custom PNG textures
 * from {@code finesse_races/skins/<race_id>/}.
 */
public class UploadCustomSkinsC2SPacket implements IFinessePacket {

    private final Map<String, byte[]> skins;

    /**
     * Creates a new upload packet containing validated {@code raceId/partName -> PNG bytes}.
     */
    public UploadCustomSkinsC2SPacket(Map<String, byte[]> skins) {
        this.skins = skins;
    }

    /**
     * Serializes the skin map into the network buffer.
     */
    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.skins.size());
        for (Map.Entry<String, byte[]> entry : this.skins.entrySet()) {
            buf.writeUtf(entry.getKey(), 64);
            buf.writeByteArray(entry.getValue());
        }
    }

    /**
     * Deserializes the skin map with strict count and byte-length bounds.
     */
    public static UploadCustomSkinsC2SPacket decode(FriendlyByteBuf buf) {
        int count = Math.min(buf.readVarInt(), CustomSkinValidator.MAX_PARTS_PER_PLAYER);
        Map<String, byte[]> map = new HashMap<>(count);
        for (int i = 0; i < count; i++) {
            String key = buf.readUtf(64);
            byte[] data = buf.readByteArray(CustomSkinValidator.MAX_FILE_BYTES);
            map.put(key, data);
        }
        return new UploadCustomSkinsC2SPacket(map);
    }

    /**
     * Hands the uploaded skin bundle to {@link CustomSkinServerRegistry} on the main server thread.
     */
    @Override
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                CustomSkinServerRegistry.handleUpload(player, this.skins);
            }
        });
        context.setPacketHandled(true);
    }
}