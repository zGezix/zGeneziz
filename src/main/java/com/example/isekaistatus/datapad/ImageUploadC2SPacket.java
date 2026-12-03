package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ImageUploadC2SPacket {
    public final int kind, index, total; public final String caption; public final byte[] data;

    public ImageUploadC2SPacket(int kind, String caption, int index, int total, byte[] data) {
        this.kind = kind; this.caption = caption; this.index = index; this.total = total; this.data = data;
    }

    public ImageUploadC2SPacket(FriendlyByteBuf buf) {
        kind = buf.readVarInt(); caption = buf.readUtf(256); index = buf.readVarInt(); total = buf.readVarInt();
        data = buf.readByteArray(DatapadServer.CHUNK);
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(kind); buf.writeUtf(caption, 256); buf.writeVarInt(index); buf.writeVarInt(total); buf.writeByteArray(data);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) DatapadServer.upload(p, kind, caption, index, total, data);
        ctx.get().setPacketHandled(true);
    }
}
