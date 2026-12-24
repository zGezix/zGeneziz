package com.example.isekaistatus.cutscene;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CutsceneS2CPacket {
    public final int action, id; public final String source; public final boolean skippable;
    public CutsceneS2CPacket(int action, int id, String source, boolean skippable) { this.action = action; this.id = id; this.source = source; this.skippable = skippable; }
    public CutsceneS2CPacket(FriendlyByteBuf b) { action = b.readVarInt(); id = b.readVarInt(); source = b.readUtf(1024); skippable = b.readBoolean(); }
    public void toBytes(FriendlyByteBuf b) { b.writeVarInt(action); b.writeVarInt(id); b.writeUtf(source, 1024); b.writeBoolean(skippable); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.CutsceneScreen.onPacket(action, id, source, skippable));
        ctx.get().setPacketHandled(true);
    }
}
