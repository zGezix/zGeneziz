package com.example.isekaistatus.hologram;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class HoloAssetReqC2SPacket {
    final String key;
    public HoloAssetReqC2SPacket(String key) { this.key = key; }
    public HoloAssetReqC2SPacket(FriendlyByteBuf buf) { key = buf.readUtf(64); }
    public void toBytes(FriendlyByteBuf buf) { buf.writeUtf(key, 64); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) HoloAssets.request(p, key);
        ctx.get().setPacketHandled(true);
    }
}
