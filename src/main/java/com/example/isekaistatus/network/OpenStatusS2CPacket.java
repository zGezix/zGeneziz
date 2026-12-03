package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** เซิร์ฟเวอร์สั่งให้ client เปิดหน้าต่างสถานะ (ใช้กับ action show_status) */
public class OpenStatusS2CPacket {
    private final boolean fromVoice;

    public OpenStatusS2CPacket(boolean fromVoice) { this.fromVoice = fromVoice; }
    public OpenStatusS2CPacket(FriendlyByteBuf buf) { this.fromVoice = buf.readBoolean(); }
    public void toBytes(FriendlyByteBuf buf) { buf.writeBoolean(fromVoice); }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ClientPacketHandler.openStatus(fromVoice)));
        ctx.setPacketHandled(true);
        return true;
    }
}
