package com.example.isekaistatus.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** ส่งข้อมูลคริสตัลจุดเกิด (ทีมทั้งหมดในเซิร์ฟ + ทีมที่ผูกไว้) ไปเปิดหน้าจอฝั่ง client */
public class CrystalInfoS2CPacket {
    public final BlockPos pos;
    public final String crystalType;
    public final List<String> allTeams;
    public final List<String> assignedTeams;
    public final boolean canEdit;

    public CrystalInfoS2CPacket(BlockPos pos, String crystalType, List<String> allTeams, List<String> assignedTeams, boolean canEdit) {
        this.pos = pos;
        this.crystalType = crystalType;
        this.allTeams = allTeams;
        this.assignedTeams = assignedTeams;
        this.canEdit = canEdit;
    }

    public CrystalInfoS2CPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.crystalType = buf.readUtf(64);
        this.allTeams = readList(buf);
        this.assignedTeams = readList(buf);
        this.canEdit = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeUtf(crystalType, 64);
        writeList(buf, allTeams);
        writeList(buf, assignedTeams);
        buf.writeBoolean(canEdit);
    }

    private static List<String> readList(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 512);
        List<String> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(buf.readUtf(64));
        return list;
    }

    private static void writeList(FriendlyByteBuf buf, List<String> list) {
        int n = Math.min(list.size(), 512);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) buf.writeUtf(list.get(i), 64);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ClientPacketHandler.crystalInfo(this)));
        ctx.setPacketHandled(true);
        return true;
    }
}
