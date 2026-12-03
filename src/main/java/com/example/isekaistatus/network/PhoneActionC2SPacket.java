package com.example.isekaistatus.network;

import com.example.isekaistatus.phone.PhoneServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** ปุ่มในแอปโทรศัพท์ → เซิร์ฟเวอร์ (ตรวจสิทธิ์ที่เซิร์ฟเวอร์ทุกครั้ง) */
public class PhoneActionC2SPacket {
    private final String action, a, b;
    private final int n1, n2;

    public PhoneActionC2SPacket(String action, String a, String b, int n1, int n2) {
        this.action = action;
        this.a = a == null ? "" : a;
        this.b = b == null ? "" : b;
        this.n1 = n1;
        this.n2 = n2;
    }

    public static PhoneActionC2SPacket of(String action, String a) {
        return new PhoneActionC2SPacket(action, a, "", 0, 0);
    }

    public PhoneActionC2SPacket(FriendlyByteBuf buf) {
        action = buf.readUtf(32);
        a = buf.readUtf(256);
        b = buf.readUtf(64);
        n1 = buf.readVarInt();
        n2 = buf.readVarInt();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUtf(action, 32);
        buf.writeUtf(a, 256);
        buf.writeUtf(b, 64);
        buf.writeVarInt(n1);
        buf.writeVarInt(n2);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer p = ctx.getSender();
            if (p != null) PhoneServer.handle(p, action, a, b, n1, n2);
        });
        ctx.setPacketHandled(true);
        return true;
    }
}
