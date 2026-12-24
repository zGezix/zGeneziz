package com.example.isekaistatus.client;

import com.example.isekaistatus.cutscene.CutsceneC2SPacket;
import com.example.isekaistatus.cutscene.CutsceneServer;
import com.example.isekaistatus.network.ModMessages;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;

/** คัตซีนวิดีโอเต็มจอ ดูพร้อมกันทั้งกลุ่ม (เซิร์ฟเป็นคนสั่งเริ่ม) */
public class CutsceneScreen extends Screen {
    private static CutsceneScreen current;
    private final int id;
    private final boolean skippable;
    private final String label;
    private WaterVideo video;
    private boolean sentReady, started, finished;
    private long openedAt = System.currentTimeMillis(), escDownAt = -1, playAt;
    private String error;

    private CutsceneScreen(int id, String source, boolean skippable) {
        super(Component.literal("Cutscene"));
        this.id = id; this.skippable = skippable;
        this.label = source.contains("/") ? source.substring(source.lastIndexOf('/') + 1) : source;
        String uri = resolve(source);
        if (uri == null) error = "ไม่พบไฟล์ " + source + " ใน config/isekaistatus/cutscenes";
        else if (!WaterVideo.available()) error = "ต้องลงม็อด WaterMedia";
        else {
            video = WaterVideo.open(uri);
            if (video == null) error = "เปิดวิดีโอไม่ได้";
        }
    }

    private static String resolve(String src) {
        if (src.contains("://")) return src;
        Path dir = FMLPaths.CONFIGDIR.get().resolve("isekaistatus").resolve("cutscenes");
        try { Files.createDirectories(dir); } catch (Exception ignored) {}
        Path f = dir.resolve(src).normalize();
        if (!f.startsWith(dir)) return null;
        if (!Files.exists(f) && !src.contains(".")) f = dir.resolve(src + ".mp4");
        return Files.exists(f) ? f.toUri().toString() : null;
    }

    // ---------------- packets ----------------
    public static void onPacket(int action, int id, String source, boolean skippable) {
        Minecraft mc = Minecraft.getInstance();
        switch (action) {
            case CutsceneServer.LOAD -> {
                if (current != null) current.finish(false);
                current = new CutsceneScreen(id, source, skippable);
                mc.setScreen(current);
                if (current.error != null) current.send(CutsceneServer.FAIL);
            }
            case CutsceneServer.PLAY -> { if (current != null && current.id == id) current.start(); }
            case CutsceneServer.STOP -> { if (current != null && current.id == id) current.finish(false); }
        }
    }

    private void send(int action) { ModMessages.sendToServer(new CutsceneC2SPacket(action, id)); }

    private void start() {
        if (started || video == null) return;
        started = true;
        playAt = System.currentTimeMillis();
        Minecraft.getInstance().getMusicManager().stopPlaying();
        video.play();
    }

    private void finish(boolean notify) {
        if (finished) return;
        finished = true;
        if (notify) send(CutsceneServer.DONE);
        if (video != null) { video.stop(); video.release(); video = null; }
        if (current == this) current = null;
        if (Minecraft.getInstance().screen == this) Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void tick() {
        if (finished) return;
        if (error != null) {
            if (System.currentTimeMillis() - openedAt > 3500) finish(false);
            return;
        }
        if (video == null) return;
        float vol = Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER);
        video.volume(Math.round(vol * 100));
        if (!sentReady && video.ready()) { sentReady = true; send(CutsceneServer.READY); }
        if (video.error()) { error = "เล่นวิดีโอไม่ได้"; openedAt = System.currentTimeMillis(); send(sentReady ? CutsceneServer.DONE : CutsceneServer.FAIL); return; }
        if (started && System.currentTimeMillis() - playAt > 1500 && video.ended()) finish(true);
        if (skippable && escDownAt > 0 && System.currentTimeMillis() - escDownAt > 1000) finish(true);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xFF000000);
        if (video != null && started) {
            int tex = video.texture(), vw = video.width(), vh = video.height();
            if (tex > 0 && vw > 0 && vh > 0) {
                float k = Math.min(width / (float) vw, height / (float) vh);
                float w = vw * k, h = vh * k, x = (width - w) / 2f, y = (height - h) / 2f;
                quad(g, tex, x, y, w, h);
            }
            if (video.buffering()) g.drawCenteredString(font, "กำลังโหลด…", width / 2, height - 20, 0x88FFFFFF);
        } else if (error == null) {
            long t = System.currentTimeMillis() - openedAt;
            String dots = ".".repeat((int) (t / 400 % 4));
            g.drawCenteredString(font, (sentReady ? "รอผู้เล่นคนอื่น" : "กำลังโหลดคัตซีน") + dots, width / 2, height / 2 - 4, 0xFFB8ECFF);
            g.drawCenteredString(font, label, width / 2, height / 2 + 10, 0x66FFFFFF);
        }
        if (error != null) g.drawCenteredString(font, "✖ " + error, width / 2, height / 2 - 4, 0xFFFF6B6B);
        if (skippable && started) {
            String hint = "กด ESC ค้างเพื่อข้าม";
            if (escDownAt > 0) {
                float k = Math.min(1f, (System.currentTimeMillis() - escDownAt) / 1000f);
                g.fill(width - 110, height - 14, width - 110 + (int) (100 * k), height - 12, 0xCCFFFFFF);
            }
            g.drawString(font, hint, width - 10 - font.width(hint), height - 26, 0x66FFFFFF, false);
        }
    }

    private static void quad(GuiGraphics g, int tex, float x, float y, float w, float h) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.disableBlend();
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.vertex(m, x, y + h, 0).uv(0, 1).endVertex();
        b.vertex(m, x + w, y + h, 0).uv(1, 1).endVertex();
        b.vertex(m, x + w, y, 0).uv(1, 0).endVertex();
        b.vertex(m, x, y, 0).uv(0, 0).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { if (skippable && started && escDownAt < 0) escDownAt = System.currentTimeMillis(); return true; }
        return true; // กันปุ่มอื่นทั้งหมดระหว่างคัตซีน
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) escDownAt = -1;
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        // ถูกปิดจากที่อื่น (เช่นหน้าตาย/ตัดการเชื่อมต่อ) → ปล่อยทรัพยากร
        if (!finished) finish(true);
        super.removed();
    }
}
