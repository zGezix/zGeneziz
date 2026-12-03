package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** จำนวนชาร์จ Counter Burst ของผู้เล่น (gained = เพิ่งได้ใหม่ → เล่นแอนิเมชันเด้ง) */
public class BurstChargesS2CPacket {
    public final int charges;
    public final boolean gained;

    public BurstChargesS2CPacket(int charges, boolean gained) {
        this.charges = charges;
        this.gained = gained;
    }

    public BurstChargesS2CPacket(FriendlyByteBuf buf) {
        charges = buf.readVarInt();
        gained = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(charges);
        buf.writeBoolean(gained);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.BurstHud.setCharges(charges, gained)));
        ctx.setPacketHandled(true);
        return true;
    }
}
