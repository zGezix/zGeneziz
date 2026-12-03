package com.example.isekaistatus.hologram;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class HoloAssetDataS2CPacket {
    public final String key; public final int index, total; public final byte[] data;

    public HoloAssetDataS2CPacket(String key, int index, int total, byte[] data) {
        this.key = key; this.index = index; this.total = total; this.data = data;
    }

    public HoloAssetDataS2CPacket(FriendlyByteBuf buf) {
        key = buf.readUtf(64); index = buf.readVarInt(); total = buf.readVarInt(); data = buf.readByteArray(HoloAssets.CHUNK + 16);
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(key, 64); buf.writeVarInt(index); buf.writeVarInt(total); buf.writeByteArray(data);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.HoloAssetCache.onData(key, index, total, data));
        ctx.get().setPacketHandled(true);
    }
}
