package com.example.isekaistatus.client.datapad;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.datapad.ImageReqC2SPacket;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** โหลดรูป IG จากเซิร์ฟตามต้องการ แล้วเก็บเป็น texture */
public final class ImageCache {
    public record Img(ResourceLocation id, int w, int h) {}
    private static final Map<String, Img> CACHE = new HashMap<>();
    private static final Set<String> REQUESTED = new HashSet<>();
    private static Img preview;
    private static int previewSeq;

    public static Img get(String name) {
        if (name == null || name.isEmpty()) return null;
        Img i = CACHE.get(name);
        if (i == null && REQUESTED.add(name)) ModMessages.sendToServer(new ImageReqC2SPacket(name));
        return i;
    }

    public static void onData(String name, byte[] data) {
        if (data.length == 0) return;
        try {
            BufferedImage img = ImageUtil.decode(data);
            CACHE.put(name, register("datapad/img_" + name.replace(".jpg", ""), img));
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.warn("[Datapad] bad image {}", name);
        }
    }

    public static Img setPreview(BufferedImage img) {
        clearPreview();
        preview = register("datapad/preview_" + (previewSeq++), ImageUtil.scaled(img, 512));
        return preview;
    }

    public static void clearPreview() {
        if (preview != null) Minecraft.getInstance().getTextureManager().release(preview.id());
        preview = null;
    }

    private static Img register(String path, BufferedImage img) {
        DynamicTexture tex = new DynamicTexture(ImageUtil.toNative(img));
        ResourceLocation id = new ResourceLocation(IsekaiStatusMod.MOD_ID, path);
        Minecraft.getInstance().getTextureManager().register(id, tex);
        return new Img(id, img.getWidth(), img.getHeight());
    }

    private ImageCache() {}
}
