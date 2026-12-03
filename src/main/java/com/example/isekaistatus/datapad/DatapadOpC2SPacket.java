package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class DatapadOpC2SPacket {
    public final String op; public final CompoundTag data;

    public DatapadOpC2SPacket(String op, CompoundTag data) {
        this.op = op; this.data = data;
    }

    public DatapadOpC2SPacket(FriendlyByteBuf buf) {
        op = buf.readUtf(32);
        CompoundTag t = buf.readNbt(new NbtAccounter(65536));
        data = t == null ? new CompoundTag() : t;
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(op, 32);
        buf.writeNbt(data);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) DatapadServer.handle(p, op, data);
        ctx.get().setPacketHandled(true);
    }
}
