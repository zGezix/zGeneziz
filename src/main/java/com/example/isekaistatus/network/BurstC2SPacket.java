package com.example.isekaistatus.network;

import com.example.isekaistatus.combo.ComboBurst;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** ผู้เล่นกดปุ่ม Counter Burst — เซิร์ฟเวอร์ตรวจชาร์จเองเสมอ */
public class BurstC2SPacket {
    public BurstC2SPacket() {}

    public BurstC2SPacket(FriendlyByteBuf buf) {}

    public void toBytes(FriendlyByteBuf buf) {}

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer p = ctx.getSender();
            if (p != null) ComboBurst.activate(p);
        });
        ctx.setPacketHandled(true);
        return true;
    }
}
