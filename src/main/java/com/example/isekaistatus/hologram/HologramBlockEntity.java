package com.example.isekaistatus.hologram;

import com.example.isekaistatus.spawn.ModBlocks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/** เก็บค่าของเครื่องฉายโฮโลแกรม: ใคร, รัศมีที่คนเดินเข้ามาแล้วโผล่, ขนาด, การหัน */
public class HologramBlockEntity extends BlockEntity {
    public static final int MODE_FIXED = 0, MODE_SPIN = 1, MODE_LOOK = 2;

    public String targetName = "";
    @Nullable public CompoundTag profileTag;
    public float radius = 6f, scale = 1f, yaw = 0f, height = 0f;
    public int mode = MODE_LOOK;
    public boolean showName = true;
    /** รูปลักษณ์ที่แช่แข็งไว้ (ว่าง = ใช้สกินปัจจุบันของผู้เล่น) */
    public String skinKey = "", figKey = "";
    public boolean slim;

    // ฝั่ง client เท่านั้น
    public float appear;
    public long lastFrame;
    public Object clientCache;

    public HologramBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.HOLOGRAM_BE.get(), pos, state);
    }

    @Nullable
    public GameProfile profile() {
        if (profileTag == null) return null;
        return NbtUtils.readGameProfile(profileTag);
    }

    public void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Target", targetName);
        if (profileTag != null) tag.put("Profile", profileTag);
        tag.putFloat("Radius", radius);
        tag.putFloat("Scale", scale);
        tag.putFloat("Yaw", yaw);
        tag.putFloat("Height", height);
        tag.putInt("Mode", mode);
        tag.putBoolean("ShowName", showName);
        tag.putString("SkinKey", skinKey);
        tag.putString("FigKey", figKey);
        tag.putBoolean("Slim", slim);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        targetName = tag.getString("Target");
        CompoundTag old = profileTag;
        profileTag = tag.contains("Profile") ? tag.getCompound("Profile") : null;
        if (old == null ? profileTag != null : !old.equals(profileTag)) clientCache = null;
        radius = tag.contains("Radius") ? tag.getFloat("Radius") : 6f;
        scale = tag.contains("Scale") ? tag.getFloat("Scale") : 1f;
        yaw = tag.getFloat("Yaw");
        height = tag.getFloat("Height");
        mode = tag.contains("Mode") ? tag.getInt("Mode") : MODE_LOOK;
        showName = !tag.contains("ShowName") || tag.getBoolean("ShowName");
        String sk = tag.getString("SkinKey"), fk = tag.getString("FigKey");
        boolean sl = tag.getBoolean("Slim");
        if (!sk.equals(skinKey) || !fk.equals(figKey) || sl != slim) clientCache = null;
        skinKey = sk; figKey = fk; slim = sl;
    }

    public boolean frozen() { return !skinKey.isEmpty() || !figKey.isEmpty(); }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1.5, 0, 1.5).expandTowards(0, 3 + 2.5 * scale + height, 0);
    }
}
