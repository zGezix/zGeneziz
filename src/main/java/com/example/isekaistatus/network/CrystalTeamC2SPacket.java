package com.example.isekaistatus.network;

import com.example.isekaistatus.spawn.SpawnCrystalBlock;
import com.example.isekaistatus.spawn.SpawnCrystalData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** OP กดเพิ่ม/ลบทีมในหน้าจอคริสตัล — เซิร์ฟเวอร์ตรวจสิทธิ์อีกรอบเสมอ */
public class CrystalTeamC2SPacket {
    private final BlockPos pos;
    private final String team;
    private final boolean add;

    public CrystalTeamC2SPacket(BlockPos pos, String team, boolean add) {
        this.pos = pos;
        this.team = team;
        this.add = add;
    }

    public CrystalTeamC2SPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.team = buf.readUtf(64);
        this.add = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeUtf(team, 64);
        buf.writeBoolean(add);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            if (!player.hasPermissions(2)) {
                player.displayClientMessage(Component.literal("เฉพาะ OP เท่านั้นที่เปลี่ยนทีมของจุดเกิดได้").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(pos)) > 16 * 16) return;
            BlockState state = player.level().getBlockState(pos);
            if (!(state.getBlock() instanceof SpawnCrystalBlock crystal)) return;

            SpawnCrystalData data = SpawnCrystalData.get(player.server);
            SpawnCrystalData.Entry entry = data.getOrCreate(player.level().dimension(), pos, crystal.getCrystalType());

            if (add) {
                if (player.getScoreboard().getPlayerTeam(team) == null) return;
                if (!entry.teams.contains(team)) {
                    if (entry.teams.size() >= SpawnCrystalData.MAX_TEAMS) {
                        player.displayClientMessage(Component.literal("จุดเกิด 1 จุดใส่ได้สูงสุด " + SpawnCrystalData.MAX_TEAMS + " ทีม").withStyle(ChatFormatting.RED), true);
                    } else {
                        entry.teams.add(team);
                        data.setDirty();
                    }
                }
            } else if (entry.teams.remove(team)) {
                data.setDirty();
            }
            SpawnCrystalBlock.sendInfo(player, pos, crystal.getCrystalType());
        });
        ctx.setPacketHandled(true);
        return true;
    }
}
