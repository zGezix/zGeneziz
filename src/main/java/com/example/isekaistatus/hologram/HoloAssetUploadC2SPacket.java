package com.example.isekaistatus.hologram;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** อัปโหลดสกิน/Figura ให้โฮโลแกรมเป็นชิ้นๆ (OP) */
public class HoloAssetUploadC2SPacket {
    final BlockPos pos; final int kind, index, total; final boolean slim; final byte[] data;

    public HoloAssetUploadC2SPacket(BlockPos pos, int kind, boolean slim, int index, int total, byte[] data) {
        this.pos = pos; this.kind = kind; this.slim = slim; this.index = index; this.total = total; this.data = data;
    }

    public HoloAssetUploadC2SPacket(FriendlyByteBuf buf) {
        pos = buf.readBlockPos(); kind = buf.readVarInt(); slim = buf.readBoolean();
        index = buf.readVarInt(); total = buf.readVarInt(); data = buf.readByteArray(HoloAssets.CHUNK);
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos); buf.writeVarInt(kind); buf.writeBoolean(slim);
        buf.writeVarInt(index); buf.writeVarInt(total); buf.writeByteArray(data);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) HoloAssets.upload(p, pos, kind, slim, index, total, data);
        ctx.get().setPacketHandled(true);
    }
}
