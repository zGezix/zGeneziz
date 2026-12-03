package com.example.isekaistatus.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * ผู้เล่นจำลองฝั่ง client สำหรับโฮโลแกรม (ไม่ได้อยู่ในโลกจริง)
 * - โหมดปกติ: ใช้ UUID ของผู้เล่นตัวจริง → สกิน/Figura ตามที่คนนั้นใช้อยู่ตอนนี้
 * - โหมดแช่แข็ง: ใช้ UUID ปลอม + สกิน/Figura ที่บันทึกไว้ → คนนั้นเปลี่ยนสกินทีหลัง โฮโลก็ไม่เปลี่ยน
 */
public class HologramPlayer extends RemotePlayer {
    private ResourceLocation skin;
    private String model;
    private final String skinKey;
    private final boolean slim;

    public HologramPlayer(ClientLevel level, GameProfile profile, String skinKey, boolean slim) {
        super(level, profile);
        this.skinKey = skinKey == null ? "" : skinKey;
        this.slim = slim;
        getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7F);
        invalidateCaps();
        noPhysics = true;
    }

    private void loadSkin() {
        if (skin != null) return;
        if (!skinKey.isEmpty()) {
            ResourceLocation rl = HoloAssetCache.skin(skinKey);
            if (rl != null) { skin = rl; model = slim ? "slim" : "default"; return; }
            // ยังโหลดไม่เสร็จ: ใช้สกินชั่วคราว แต่ไม่ cache ไว้
            return;
        }
        try {
            Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> map = Minecraft.getInstance().getSkinManager().getInsecureSkinInformation(getGameProfile());
            MinecraftProfileTexture t = map.get(MinecraftProfileTexture.Type.SKIN);
            if (t != null) {
                skin = Minecraft.getInstance().getSkinManager().registerTexture(t, MinecraftProfileTexture.Type.SKIN);
                model = "slim".equals(t.getMetadata("model")) ? "slim" : "default";
                return;
            }
        } catch (Throwable ignored) {}
        skin = DefaultPlayerSkin.getDefaultSkin(getUUID());
        model = DefaultPlayerSkin.getSkinModelName(getUUID());
    }

    @Override
    public ResourceLocation getSkinTextureLocation() {
        loadSkin();
        return skin != null ? skin : DefaultPlayerSkin.getDefaultSkin(getUUID());
    }

    @Override
    public String getModelName() {
        loadSkin();
        return model != null ? model : (slim ? "slim" : "default");
    }

    @Override
    public boolean isSpectator() { return false; }

    @Override
    public boolean isCreative() { return false; }

    @Override
    public boolean shouldShowName() { return false; }
}
