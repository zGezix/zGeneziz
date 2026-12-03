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
 * ใช้ UUID ของผู้เล่นตัวจริง → Figura จะโหลด avatar ของคนนั้นมาแสดงให้เอง
 */
public class HologramPlayer extends RemotePlayer {
    private ResourceLocation skin;
    private String model;

    public HologramPlayer(ClientLevel level, GameProfile profile) {
        super(level, profile);
        getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7F); // โชว์ชั้นหมวก/เสื้อ/แขนเสื้อของสกิน
        invalidateCaps(); // ไม่ให้ Epic Fight จับไปวาดแทน (เอนทิตีนี้ไม่ได้เข้าโลกจริง)
        noPhysics = true;
    }

    private void loadSkin() {
        if (skin != null) return;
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
        return skin;
    }

    @Override
    public String getModelName() {
        loadSkin();
        return model;
    }

    @Override
    public boolean isSpectator() { return false; }

    @Override
    public boolean isCreative() { return false; }

    @Override
    public boolean shouldShowName() { return false; }
}
