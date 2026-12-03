package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** เปิดหน้าตั้งค่า Arena Core: ค่าปัจจุบันของไอเทม + สนามที่ผู้เล่นยืนอยู่ (ถ้ามี) */
public class CoreConfigS2CPacket {
    public final int radius, height, hereRadius, hereHeight;
    public final String name, hereName;

    public CoreConfigS2CPacket(int radius, int height, String name, String hereName, int hereRadius, int hereHeight) {
        this.radius = radius;
        this.height = height;
        this.name = name;
        this.hereName = hereName;
        this.hereRadius = hereRadius;
        this.hereHeight = hereHeight;
    }

    public CoreConfigS2CPacket(FriendlyByteBuf buf) {
        radius = buf.readVarInt();
        height = buf.readVarInt();
        name = buf.readUtf(64);
        hereName = buf.readUtf(64);
        hereRadius = buf.readVarInt();
        hereHeight = buf.readVarInt();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(radius);
        buf.writeVarInt(height);
        buf.writeUtf(name, 64);
        buf.writeUtf(hereName, 64);
        buf.writeVarInt(hereRadius);
        buf.writeVarInt(hereHeight);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ClientPacketHandler.coreConfig(this)));
        ctx.setPacketHandled(true);
        return true;
    }
}
