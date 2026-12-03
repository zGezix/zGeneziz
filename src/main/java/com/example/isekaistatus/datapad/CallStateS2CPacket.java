package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CallStateS2CPacket {
    public final int state; public final String name, number; public final long elapsed; public final boolean muted;

    public CallStateS2CPacket(int state, String name, String number, long elapsed, boolean muted) {
        this.state = state; this.name = name; this.number = number; this.elapsed = elapsed; this.muted = muted;
    }

    public CallStateS2CPacket(FriendlyByteBuf buf) {
        state = buf.readVarInt(); name = buf.readUtf(64); number = buf.readUtf(32); elapsed = buf.readLong(); muted = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(state); buf.writeUtf(name, 64); buf.writeUtf(number, 32); buf.writeLong(elapsed); buf.writeBoolean(muted);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.datapad.DatapadClient.onCall(state, name, number, elapsed, muted));
        ctx.get().setPacketHandled(true);
    }
}
