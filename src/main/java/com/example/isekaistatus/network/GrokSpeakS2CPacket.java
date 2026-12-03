package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** ข้อความตอบกลับของ Grok ให้ client อ่านออกเสียงด้วยเสียงของ Windows */
public class GrokSpeakS2CPacket {
    private final String text;

    public GrokSpeakS2CPacket(String text) { this.text = text.length() > 400 ? text.substring(0, 400) : text; }
    public GrokSpeakS2CPacket(FriendlyByteBuf buf) { this.text = buf.readUtf(1024); }
    public void toBytes(FriendlyByteBuf buf) { buf.writeUtf(text, 1024); }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ClientPacketHandler.speak(text)));
        ctx.setPacketHandled(true);
        return true;
    }
}
