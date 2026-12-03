package com.example.isekaistatus.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * หน้าต่างสถานะแบบโฮโลแกรม 3 มิติ ลอยเอียงอยู่ด้านขวาของผู้เล่น (สไตล์ SAO)
 * - วาดด้วยมุมมองแบบ perspective จริง ขอบขวาจะดูไกลกว่า/เล็กกว่าขอบซ้าย
 * - ไหวตามการหันหัวของผู้เล่นนิดๆ เหมือนลอยตามตัว
 * - แบ่งเป็น 3 การ์ดซ้อนกัน: ข้อมูลตัวละคร / แถบพลัง / ค่าสถานะ
 * - ดูอย่างเดียว ไม่มีอัปเกรด เดิน/สู้ได้ขณะเปิด
 *
 * แอนิเมชันเปิด (ตามภาพร่างแรก): จุดเล็ก → ยืดซ้าย-ขวา → ยืดขึ้น-ลง → การ์ดเลื่อนเข้ามาทีละใบ
 */
public final class StatusOverlay implements IGuiOverlay {
    public static final StatusOverlay INSTANCE = new StatusOverlay();

    private static final int W = 200, H = 232;
    private static final float TILT_DEG = 14f;      // หันเข้าหาผู้เล่นเล็กน้อย (ขอบขวาไกลกว่านิดนึง)
    private static final float SHEAR = 0.32f;       // ขอบบน-ล่างลาดลงไปทางขวา ด้านข้างตั้งตรง (ตามภาพร่าง)
    private static final float SCALE = 1.25f;
    private static final float FOV_DEG = 50f;
    private static final float OPEN_MS = 700f, CLOSE_MS = 380f;

    private static final int BG = 0x0A192F, CYAN = 0x00E5FF, LABEL = 0x9FB3C8;

    private static boolean target = false;
    private static float fromProgress = 0f;
    private static long changedAt = 0L;
    private static long autoCloseAt = -1L;

    public static void toggle() {
        setTarget(!target);
        autoCloseAt = -1L;
    }

    /** เปิดหน้าต่าง; autoCloseMs > 0 = ปิดเองหลังเวลานี้ */
    public static void open(long autoCloseMs) {
        setTarget(true);
        autoCloseAt = autoCloseMs > 0 ? System.currentTimeMillis() + autoCloseMs : -1L;
    }

    private static void setTarget(boolean open) {
        if (target == open) return;
        fromProgress = progress(System.currentTimeMillis());
        changedAt = System.currentTimeMillis();
        target = open;
    }

    private static float progress(long now) {
        float dt = now - changedAt;
        float p = target ? fromProgress + dt / OPEN_MS : fromProgress - dt / CLOSE_MS;
        return Mth.clamp(p, 0f, 1f);
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0f, 1f);
        float u = 1f - t;
        return 1f - u * u * u;
    }

    private static int argb(float alpha, int rgb) {
        int a = Mth.clamp((int) (alpha * 255f), 0, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) return;

        long now = System.currentTimeMillis();
        if (autoCloseAt > 0 && now >= autoCloseAt) {
            autoCloseAt = -1L;
            setTarget(false);
        }
        float p = progress(now);
        if (p <= 0f) return;

        // ไหวตามการหันหัว (ใช้ค่าเดียวกับที่ Minecraft ใช้ทำให้มือไหว)
        float yawSway = Mth.clamp(player.getViewYRot(partialTick) - Mth.lerp(partialTick, player.yBobO, player.yBob), -20f, 20f);
        float pitchSway = Mth.clamp(player.getViewXRot(partialTick) - Mth.lerp(partialTick, player.xBobO, player.xBob), -15f, 15f);

        g.flush();
        Matrix4f oldProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSorting = RenderSystem.getVertexSorting();
        PoseStack modelView = RenderSystem.getModelViewStack();
        PoseStack ps = g.pose();

        float tanHalf = (float) Math.tan(Math.toRadians(FOV_DEG / 2f));
        float dist = (sh / 2f) / tanHalf; // ระยะที่ทำให้พิกัด GUI ตรงกับจอพอดีที่ z = 0
        Matrix4f proj = new Matrix4f().scale(1f, -1f, 1f)
                .perspective((float) Math.toRadians(FOV_DEG), sw / (float) sh, 1f, dist * 4f);

        RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
        modelView.pushPose();
        modelView.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.enableBlend();

        ps.pushPose();
        ps.setIdentity();
        try {
            ps.translate(-sw / 2f, -sh / 2f, -dist);
            float pivotX = sw - W * SCALE * 0.62f + yawSway * -1.2f;
            float pivotY = sh * 0.44f + pitchSway * -1.0f;
            ps.translate(pivotX, pivotY, 0f);
            ps.mulPose(Axis.YP.rotationDegrees(TILT_DEG + yawSway * 0.35f));
            ps.mulPose(Axis.XP.rotationDegrees(pitchSway * 0.25f));
            ps.mulPoseMatrix(new Matrix4f().m01(SHEAR)); // y += SHEAR * x
            ps.scale(SCALE, SCALE, SCALE);
            drawPanel(g, ps, mc, player, p);
        } finally {
            g.flush();
            ps.popPose();
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(oldProj, oldSorting);
            RenderSystem.disableBlend();
        }
    }

    /** วาดแผงในพิกัดของแผงเอง (จุด 0,0 อยู่กลางแผง) */
    private void drawPanel(GuiGraphics g, PoseStack ps, Minecraft mc, LocalPlayer player, float p) {
        float a = easeOut(p / 0.28f);             // เฟส 1: ยืดกว้าง
        float b = easeOut((p - 0.28f) / 0.32f);   // เฟส 2: ยืดสูง
        int w = (int) Mth.lerp(a, 6, W);
        int h = (int) (b > 0 ? Mth.lerp(b, 3, H) : Mth.lerp(a, 6, 3));
        int x0 = -w / 2, y0 = -h / 2;

        // กรอบนอก (โปร่งใส)
        g.fill(x0, y0, x0 + w, y0 + h, argb(0.30f, BG));
        layer(ps, 0.5f);
        g.renderOutline(x0, y0, w, h, argb(b < 1f ? 1f : 0.85f, b < 1f ? 0xBFFBFF : CYAN));
        if (b < 1f && p < 0.6f) g.fill(x0, -1, x0 + w, 1, argb(0.9f * (1f - b), 0xFFFFFF));
        layer(ps, -0.5f);
        if (p < 0.6f) return;

        int left = -W / 2, top = -H / 2, right = W / 2;
        Font font = mc.font;

        // หัวข้อ
        float ha = Mth.clamp((p - 0.6f) / 0.12f, 0f, 1f);
        layer(ps, 1f);
        g.fill(left + 8, top + 7, right - 8, top + 22, argb(0.45f * ha, CYAN));
        layer(ps, 1f);
        if (ha > 0.05f) g.drawCenteredString(font, "§l[ STATUS ]", 0, top + 11, argb(ha, 0xE8FEFF));
        layer(ps, -2f);

        // การ์ด 3 ใบ เลื่อนเข้ามาทีละใบ
        float c1 = cardAlpha(p, 0.66f), c2 = cardAlpha(p, 0.74f), c3 = cardAlpha(p, 0.82f);
        if (c1 > 0f) card1(g, ps, font, mc, player, left + 8, top + 28, W - 16, 48, c1);
        if (c2 > 0f) card2(g, ps, font, player, left + 8, top + 82, W - 16, 72, c2);
        if (c3 > 0f) card3(g, ps, font, mc, player, left + 8, top + 160, W - 16, 64, c3);
    }

    private static float cardAlpha(float p, float start) {
        return easeOut((p - start) / 0.18f);
    }

    /** ขยับเลเยอร์เข้าหากล้องนิดนึง กันภาพซ้อนกระพริบ (z-fighting) */
    private static void layer(PoseStack ps, float dz) {
        ps.translate(0f, 0f, dz);
    }

    private void cardFrame(GuiGraphics g, PoseStack ps, int x, int y, int w, int h, float alpha) {
        int slide = (int) ((1f - alpha) * 24f);
        ps.pushPose();
        ps.translate(slide, 0f, 0f);
        g.fill(x, y, x + w, y + h, argb(0.78f * alpha, BG));
        layer(ps, 1f);
        g.renderOutline(x, y, w, h, argb(0.65f * alpha, CYAN));
        g.fill(x, y, x + 3, y + h, argb(0.9f * alpha, CYAN)); // แถบสีด้านซ้าย
        layer(ps, 1f);
    }

    // การ์ด 1: รูปหน้า ชื่อ เลเวล
    private void card1(GuiGraphics g, PoseStack ps, Font font, Minecraft mc, LocalPlayer player, int x, int y, int w, int h, float alpha) {
        cardFrame(g, ps, x, y, w, h, alpha);
        if (alpha > 0.05f) {
            RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
            PlayerFaceRenderer.draw(g, player.getSkinTextureLocation(), x + 10, y + 8, 32);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            g.renderOutline(x + 9, y + 7, 34, 34, argb(0.8f * alpha, CYAN));
            g.drawString(font, player.getName().getString(), x + 50, y + 10, argb(alpha, 0xFFE066), false);
            g.drawString(font, "LV. " + player.experienceLevel, x + 50, y + 26, argb(alpha, 0x7CFC8A), false);
            String race = "RACE: HUMAN";
            g.drawString(font, race, x + w - 8 - font.width(race), y + 26, argb(alpha, LABEL), false);
        }
        ps.popPose();
    }

    // การ์ด 2: HP / FOOD / EXP
    private void card2(GuiGraphics g, PoseStack ps, Font font, LocalPlayer player, int x, int y, int w, int h, float alpha) {
        cardFrame(g, ps, x, y, w, h, alpha);
        if (alpha > 0.05f) {
            float hp = player.getHealth(), maxHp = player.getMaxHealth();
            bar(g, ps, font, x, x + w, y + 5, "HP", String.format("%.0f / %.0f", hp, maxHp), hp / Math.max(1f, maxHp), 0xFF4D5E, alpha);
            int food = player.getFoodData().getFoodLevel();
            bar(g, ps, font, x, x + w, y + 27, "FOOD", food + " / 20", food / 20f, 0xFFA040, alpha);
            bar(g, ps, font, x, x + w, y + 49, "EXP", Math.round(player.experienceProgress * 100) + "%", player.experienceProgress, 0x7CFC8A, alpha);
        }
        ps.popPose();
    }

    // การ์ด 3: ค่าสถานะจริง
    private void card3(GuiGraphics g, PoseStack ps, Font font, Minecraft mc, LocalPlayer player, int x, int y, int w, int h, float alpha) {
        cardFrame(g, ps, x, y, w, h, alpha);
        if (alpha > 0.05f) {
            double atk = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            int def = player.getArmorValue();
            double spd = player.getAttributeValue(Attributes.MOVEMENT_SPEED) / 0.1 * 100.0;
            int mid = x + w / 2 + 2;
            stat(g, font, x + 10, y + 7, "ATK", String.format("%.1f", atk), 0xFF6B6B, alpha);
            stat(g, font, mid, y + 7, "DEF", String.valueOf(def), 0x8AB4FF, alpha);
            stat(g, font, x + 10, y + 21, "SPD", String.format("%.0f%%", spd), 0x7FF6FF, alpha);

            String teamName = "-";
            int teamColor = 0xFFFFFF;
            if (mc.level != null) {
                PlayerTeam team = mc.level.getScoreboard().getPlayersTeam(player.getScoreboardName());
                if (team != null) {
                    teamName = team.getDisplayName().getString();
                    Integer col = team.getColor().getColor();
                    if (col != null) teamColor = col;
                }
            }
            stat(g, font, mid, y + 21, "TEAM", trim(font, teamName, x + w - 8 - mid - 32), teamColor, alpha);

            g.fill(x + 8, y + 35, x + w - 8, y + 36, argb(0.5f * alpha, CYAN));
            String world = mc.level != null ? mc.level.dimension().location().getPath().toUpperCase() : "?";
            stat(g, font, x + 10, y + 41, "WORLD", trim(font, world, w - 60), 0xFFFFFF, alpha);
            stat(g, font, x + 10, y + 52, "POS", player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ(), 0xFFFFFF, alpha);
        }
        ps.popPose();
    }

    private static void bar(GuiGraphics g, PoseStack ps, Font font, int left, int right, int y, String label, String value, float ratio, int color, float alpha) {
        g.drawString(font, label, left + 10, y, argb(alpha, LABEL), false);
        g.drawString(font, value, right - 10 - font.width(value), y, argb(alpha, 0xFFFFFF), false);
        int bx0 = left + 10, bx1 = right - 10, by = y + 10;
        g.fill(bx0, by, bx1, by + 5, argb(0.6f * alpha, 0x000000));
        ps.pushPose();
        layer(ps, 0.5f);
        int fillTo = bx0 + (int) ((bx1 - bx0) * Mth.clamp(ratio, 0f, 1f));
        g.fill(bx0, by, fillTo, by + 5, argb(alpha, color));
        g.fill(bx0, by, fillTo, by + 1, argb(0.5f * alpha, 0xFFFFFF));
        ps.popPose();
    }

    private static void stat(GuiGraphics g, Font font, int x, int y, String label, String value, int color, float alpha) {
        g.drawString(font, label, x, y, argb(alpha, LABEL), false);
        g.drawString(font, value, x + 34, y, argb(alpha, color), false);
    }

    private static String trim(Font font, String s, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (font.width(s) <= maxWidth) return s;
        return font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width("..."))) + "...";
    }
}
