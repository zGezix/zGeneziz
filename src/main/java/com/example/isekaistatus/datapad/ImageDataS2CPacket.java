package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ImageDataS2CPacket {
    public final String name; public final byte[] data;

    public ImageDataS2CPacket(String name, byte[] data) {
        this.name = name; this.data = data;
    }

    public ImageDataS2CPacket(FriendlyByteBuf buf) {
        name = buf.readUtf(64); data = buf.readByteArray(DatapadServer.MAX_IMAGE + 1024);
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(name, 64); buf.writeByteArray(data);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.datapad.ImageCache.onData(name, data));
        ctx.get().setPacketHandled(true);
    }
}
