package com.example.isekaistatus.hologram;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** บันทึกค่าโฮโลแกรม (OP เท่านั้น) แล้วดึงสกินของผู้เล่นคนนั้นจาก Mojang */
public class HologramSaveC2SPacket {
    private final HologramOpenS2CPacket d;

    public HologramSaveC2SPacket(HologramOpenS2CPacket data) { d = data; }

    public HologramSaveC2SPacket(FriendlyByteBuf buf) { d = new HologramOpenS2CPacket(buf); }

    public void toBytes(FriendlyByteBuf buf) { d.toBytes(buf); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
        if (p == null || !p.hasPermissions(2)) return;
        if (p.distanceToSqr(d.pos.getX() + 0.5, d.pos.getY() + 0.5, d.pos.getZ() + 0.5) > 64 * 64) return;
        if (!(p.level().getBlockEntity(d.pos) instanceof HologramBlockEntity be)) return;
        be.radius = Mth.clamp(d.radius, 1f, 48f);
        be.scale = Mth.clamp(d.scale, 0.25f, 6f);
        be.yaw = d.yaw % 360f;
        be.height = Mth.clamp(d.height, -2f, 12f);
        be.mode = Mth.clamp(d.mode, 0, 2);
        be.showName = d.showName;
        String name = d.name.trim();
        if (name.equals(be.targetName) && be.profileTag != null) { be.sync(); p.displayClientMessage(Component.literal("§b✦ §fบันทึกโฮโลแกรมแล้ว"), true); return; }
        be.targetName = name;
        be.skinKey = ""; be.figKey = ""; // เปลี่ยนคน → ล้างรูปลักษณ์ที่แช่แข็งไว้ของคนเก่า
        if (name.isEmpty()) { be.profileTag = null; be.sync(); return; }

        MinecraftServer server = p.server;
        GameProfile base = null;
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) base = online.getGameProfile();
        else if (server.getProfileCache() != null) base = server.getProfileCache().get(name).orElse(null);
        if (base == null) base = new GameProfile(null, name);
        p.displayClientMessage(Component.literal("§7กำลังโหลดตัวละคร " + name + "…"), true);
        SkullBlockEntity.updateGameprofile(base, filled -> server.execute(() -> {
            if (be.isRemoved() || !name.equals(be.targetName)) return;
            if (filled == null || filled.getId() == null) {
                p.displayClientMessage(Component.literal("§c✖ §fไม่พบผู้เล่นชื่อ " + name), true);
                be.profileTag = null;
            } else {
                be.profileTag = NbtUtils.writeGameProfile(new CompoundTag(), filled);
                p.displayClientMessage(Component.literal("§b✦ §fตั้งโฮโลแกรมเป็น " + filled.getName() + " แล้ว"), true);
            }
            be.sync();
        }));
    }
}
