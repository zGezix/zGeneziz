package com.example.isekaistatus.cutscene;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CutsceneC2SPacket {
    final int action, id;
    public CutsceneC2SPacket(int action, int id) { this.action = action; this.id = id; }
    public CutsceneC2SPacket(FriendlyByteBuf b) { action = b.readVarInt(); id = b.readVarInt(); }
    public void toBytes(FriendlyByteBuf b) { b.writeVarInt(action); b.writeVarInt(id); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p != null) CutsceneServer.onClient(p, action, id);
        ctx.get().setPacketHandled(true);
    }
}
