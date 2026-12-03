package com.example.isekaistatus.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** รายชื่อผู้เล่นที่อยู่ในสนามประลอง (UUID → เลเวล) ให้ client วาดโฮโลแกรมหลอดเลือด */
public class ArenaPlayersS2CPacket {
    public final Map<UUID, Integer> players;

    public ArenaPlayersS2CPacket(Map<UUID, Integer> players) {
        this.players = players;
    }

    public ArenaPlayersS2CPacket(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 1000);
        players = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) players.put(buf.readUUID(), buf.readVarInt());
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(players.size());
        players.forEach((id, lv) -> {
            buf.writeUUID(id);
            buf.writeVarInt(lv);
        });
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ArenaHologram.update(players)));
        ctx.setPacketHandled(true);
        return true;
    }
}
