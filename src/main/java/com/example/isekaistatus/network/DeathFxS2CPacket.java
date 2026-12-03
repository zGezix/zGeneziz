package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** เปิดหน้าตายแบบประจำโลก (type = ลำดับ CrystalType) ยาว ticks */
public class DeathFxS2CPacket {
    public final int type, ticks;
    public final String cause;

    public DeathFxS2CPacket(int type, int ticks, String cause) { this.type = type; this.ticks = ticks; this.cause = cause; }

    public DeathFxS2CPacket(FriendlyByteBuf buf) { type = buf.readVarInt(); ticks = buf.readVarInt(); cause = buf.readUtf(256); }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(type); buf.writeVarInt(ticks);
        buf.writeUtf(cause.length() > 250 ? cause.substring(0, 250) : cause, 256);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.DeathScreenOverlay.start(type, ticks, cause));
        ctx.get().setPacketHandled(true);
    }
}
