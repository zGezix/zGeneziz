package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class DatapadStateS2CPacket {
    public final CompoundTag data;

    public DatapadStateS2CPacket(CompoundTag data) {
        this.data = data;
    }

    public DatapadStateS2CPacket(FriendlyByteBuf buf) {
        CompoundTag t = buf.readNbt(new NbtAccounter(4_000_000));
        data = t == null ? new CompoundTag() : t;
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeNbt(data);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.datapad.DatapadClient.onState(data));
        ctx.get().setPacketHandled(true);
    }
}
