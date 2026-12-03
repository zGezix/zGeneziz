package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** สถานะสนามประลองทั้งหมด: ตำแหน่งป้ายลอยฟ้า + นักสู้ในแต่ละสนาม (ชื่อ เลเวล เลือด) */
public class ArenaPlayersS2CPacket {
    public record Fighter(UUID id, String name, int level, float health, float maxHealth) {}

    public record ArenaView(String name, String dimension, double x, double y, double z, float width, List<Fighter> fighters) {}

    public final List<ArenaView> arenas;

    public ArenaPlayersS2CPacket(List<ArenaView> arenas) {
        this.arenas = arenas;
    }

    public ArenaPlayersS2CPacket(FriendlyByteBuf buf) {
        arenas = new ArrayList<>();
        int n = Math.min(buf.readVarInt(), 64);
        for (int i = 0; i < n; i++) {
            String name = buf.readUtf(64), dim = buf.readUtf(128);
            double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
            float w = buf.readFloat();
            int m = Math.min(buf.readVarInt(), 64);
            List<Fighter> f = new ArrayList<>();
            for (int j = 0; j < m; j++) f.add(new Fighter(buf.readUUID(), buf.readUtf(64), buf.readVarInt(), buf.readFloat(), buf.readFloat()));
            arenas.add(new ArenaView(name, dim, x, y, z, w, f));
        }
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(arenas.size());
        for (ArenaView a : arenas) {
            buf.writeUtf(a.name(), 64);
            buf.writeUtf(a.dimension(), 128);
            buf.writeDouble(a.x());
            buf.writeDouble(a.y());
            buf.writeDouble(a.z());
            buf.writeFloat(a.width());
            buf.writeVarInt(a.fighters().size());
            for (Fighter f : a.fighters()) {
                buf.writeUUID(f.id());
                buf.writeUtf(f.name(), 64);
                buf.writeVarInt(f.level());
                buf.writeFloat(f.health());
                buf.writeFloat(f.maxHealth());
            }
        }
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ArenaHologram.update(arenas)));
        ctx.setPacketHandled(true);
        return true;
    }
}
