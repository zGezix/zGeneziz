package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.hologram.HoloAssetReqC2SPacket;
import com.example.isekaistatus.network.ModMessages;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.*;

/** ไฟล์รูปลักษณ์ของโฮโลแกรมฝั่ง client: ขอจากเซิร์ฟครั้งเดียว แล้ว cache ไว้ */
public final class HoloAssetCache {
    private static final Map<String, byte[]> DATA = new HashMap<>();
    private static final Map<String, ResourceLocation> SKINS = new HashMap<>();
    private static final Map<String, ByteArrayOutputStream> PARTIAL = new HashMap<>();
    private static final Map<String, Long> REQUESTED = new HashMap<>();

    public static void onData(String key, int index, int total, byte[] data) {
        ByteArrayOutputStream b = index == 0 ? new ByteArrayOutputStream() : PARTIAL.get(key);
        if (b == null) return;
        b.write(data, 0, data.length);
        if (index + 1 < total) { PARTIAL.put(key, b); return; }
        PARTIAL.remove(key);
        DATA.put(key, b.toByteArray());
    }

    /** คืนข้อมูลถ้ามีแล้ว ไม่งั้นส่งคำขอ (ซ้ำได้ทุก 15 วิ) */
    public static byte[] get(String key) {
        if (key == null || key.isEmpty()) return null;
        byte[] d = DATA.get(key);
        if (d != null) return d;
        long now = System.currentTimeMillis();
        Long last = REQUESTED.get(key);
        if (last == null || now - last > 15_000) {
            REQUESTED.put(key, now);
            ModMessages.sendToServer(new HoloAssetReqC2SPacket(key));
        }
        return null;
    }

    /** ใส่ข้อมูลที่เพิ่งอัปโหลดเอง (ไม่ต้องรอโหลดกลับ) */
    public static void put(String key, byte[] data) { DATA.put(key, data); }

    public static ResourceLocation skin(String key) {
        ResourceLocation rl = SKINS.get(key);
        if (rl != null) return rl;
        byte[] d = get(key);
        if (d == null || d.length == 0) return null;
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(d));
            rl = Minecraft.getInstance().getTextureManager().register("isekai_holo_skin", new DynamicTexture(img));
            SKINS.put(key, rl);
            return rl;
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.warn("[Hologram] bad skin {}", key);
            DATA.put(key, new byte[0]);
            return null;
        }
    }

    public static CompoundTag figura(String key) {
        byte[] d = get(key);
        if (d == null || d.length == 0) return null;
        try { return NbtIo.readCompressed(new ByteArrayInputStream(d)); }
        catch (Exception e) { DATA.put(key, new byte[0]); return null; }
    }

    private HoloAssetCache() {}
}
