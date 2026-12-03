package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** เปิดหน้าตั้งค่า Arena Core: ค่าปัจจุบันของไอเทม + สนามที่ผู้เล่นยืนอยู่ (ถ้ามี) */
public class CoreConfigS2CPacket {
    public final int radius, height, hereRadius, hereHeight;
    public final String name, hereName, preset;
    public final java.util.List<String[]> presets;

    public CoreConfigS2CPacket(int radius, int height, String name, String hereName, int hereRadius, int hereHeight, String preset, java.util.List<String[]> presets) {
        this.preset = preset;
        this.presets = presets;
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
        preset = buf.readUtf(128);
        presets = new java.util.ArrayList<>();
        int n = Math.min(buf.readVarInt(), 256);
        for (int i = 0; i < n; i++) presets.add(new String[]{buf.readUtf(128), buf.readUtf(128)});
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(radius);
        buf.writeVarInt(height);
        buf.writeUtf(name, 64);
        buf.writeUtf(hereName, 64);
        buf.writeVarInt(hereRadius);
        buf.writeVarInt(hereHeight);
        buf.writeUtf(preset, 128);
        buf.writeVarInt(presets.size());
        for (String[] p : presets) { buf.writeUtf(p[0], 128); buf.writeUtf(p[1], 128); }
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ClientPacketHandler.coreConfig(this)));
        ctx.setPacketHandled(true);
        return true;
    }
}
