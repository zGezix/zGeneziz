package com.example.isekaistatus.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** ข้อมูลที่แอปในโทรศัพท์ต้องใช้ (สนาม, ทีม, ผู้เล่นออนไลน์, มุมที่เลือก) */
public class PhoneDataS2CPacket {
    public record TeamInfo(String name, int color, List<String> members) {}

    public final boolean open, op, canGrok;
    public final List<String[]> arenas;
    public final List<TeamInfo> teams;
    public final List<String> players;
    @Nullable public final BlockPos corner1, corner2;
    /** พรีเซ็ตสิ่งปลูกสร้าง {id, ชื่อ} */
    public final List<String[]> presets;

    public PhoneDataS2CPacket(boolean open, boolean op, boolean canGrok, List<String[]> arenas, List<TeamInfo> teams,
                              List<String> players, @Nullable BlockPos corner1, @Nullable BlockPos corner2, List<String[]> presets) {
        this.presets = presets;
        this.open = open;
        this.op = op;
        this.canGrok = canGrok;
        this.arenas = arenas;
        this.teams = teams;
        this.players = players;
        this.corner1 = corner1;
        this.corner2 = corner2;
    }

    public PhoneDataS2CPacket(FriendlyByteBuf buf) {
        open = buf.readBoolean();
        op = buf.readBoolean();
        canGrok = buf.readBoolean();
        arenas = new ArrayList<>();
        int n = Math.min(buf.readVarInt(), 256);
        for (int i = 0; i < n; i++) arenas.add(new String[]{buf.readUtf(64), buf.readUtf(256), buf.readUtf(128)});
        teams = new ArrayList<>();
        n = Math.min(buf.readVarInt(), 256);
        for (int i = 0; i < n; i++) {
            String name = buf.readUtf(64);
            int col = buf.readInt();
            List<String> members = new ArrayList<>();
            int m = Math.min(buf.readVarInt(), 512);
            for (int j = 0; j < m; j++) members.add(buf.readUtf(64));
            teams.add(new TeamInfo(name, col, members));
        }
        players = new ArrayList<>();
        n = Math.min(buf.readVarInt(), 512);
        for (int i = 0; i < n; i++) players.add(buf.readUtf(64));
        corner1 = buf.readBoolean() ? buf.readBlockPos() : null;
        corner2 = buf.readBoolean() ? buf.readBlockPos() : null;
        presets = new ArrayList<>();
        n = Math.min(buf.readVarInt(), 256);
        for (int i = 0; i < n; i++) presets.add(new String[]{buf.readUtf(128), buf.readUtf(128)});
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBoolean(open);
        buf.writeBoolean(op);
        buf.writeBoolean(canGrok);
        buf.writeVarInt(arenas.size());
        for (String[] a : arenas) {
            buf.writeUtf(a[0], 64);
            buf.writeUtf(a[1], 256);
            buf.writeUtf(a.length > 2 ? a[2] : "", 128);
        }
        buf.writeVarInt(teams.size());
        for (TeamInfo t : teams) {
            buf.writeUtf(t.name(), 64);
            buf.writeInt(t.color());
            buf.writeVarInt(t.members().size());
            for (String s : t.members()) buf.writeUtf(s, 64);
        }
        buf.writeVarInt(players.size());
        for (String s : players) buf.writeUtf(s, 64);
        buf.writeBoolean(corner1 != null);
        if (corner1 != null) buf.writeBlockPos(corner1);
        buf.writeBoolean(corner2 != null);
        if (corner2 != null) buf.writeBlockPos(corner2);
        buf.writeVarInt(presets.size());
        for (String[] p : presets) { buf.writeUtf(p[0], 128); buf.writeUtf(p[1], 128); }
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.example.isekaistatus.client.ClientPacketHandler.phoneData(this)));
        ctx.setPacketHandled(true);
        return true;
    }
}
