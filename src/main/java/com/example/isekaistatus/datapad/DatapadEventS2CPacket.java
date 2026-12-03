package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class DatapadEventS2CPacket {
    public final int type; public final String title, body;

    public DatapadEventS2CPacket(int type, String title, String body) {
        this.type = type; this.title = title; this.body = body;
    }

    public DatapadEventS2CPacket(FriendlyByteBuf buf) {
        type = buf.readVarInt(); title = buf.readUtf(128); body = buf.readUtf(512);
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(type); buf.writeUtf(title.length() > 120 ? title.substring(0, 120) : title, 128);
        buf.writeUtf(body.length() > 500 ? body.substring(0, 500) : body, 512);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.datapad.DatapadClient.onEvent(type, title, body));
        ctx.get().setPacketHandled(true);
    }
}
