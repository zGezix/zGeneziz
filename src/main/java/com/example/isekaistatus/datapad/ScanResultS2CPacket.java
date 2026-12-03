package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** ผลการสแกน (หรือข้อมูลสำหรับหน้าแก้ไขของ OP เมื่อมี "edit") */
public class ScanResultS2CPacket {
    public final CompoundTag data;
    public ScanResultS2CPacket(CompoundTag data) { this.data = data; }
    public ScanResultS2CPacket(FriendlyByteBuf buf) { CompoundTag t = buf.readNbt(new NbtAccounter(65536)); data = t == null ? new CompoundTag() : t; }
    public void toBytes(FriendlyByteBuf buf) { buf.writeNbt(data); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.datapad.DatapadClient.onScan(data));
        ctx.get().setPacketHandled(true);
    }
}
