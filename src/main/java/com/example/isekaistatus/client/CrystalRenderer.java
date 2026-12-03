package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.spawn.SpawnCrystalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/**
 * วาดคริสตัลจุดเกิดขนาดใหญ่ทั้ง 4 แบบด้วยโค้ด (ไม่ต้องใช้โมเดลภายนอก)
 *  CYBER   : แท่งเหล็กใหญ่ + เศษเหล็กแหลมลอยรอบๆ (ไม่เกิน 3 บล็อก) + ขีดพลังงานหลากสีวิ่ง
 *  FANTASY : คริสตัลม่วง-ชมพูหมุนช้าๆ + คริสตัลเล็กโคจรรอบ
 *  DEMON   : คริสตัลแดงเลือด หนามแหลม + วงออร่ามืดหมุน + เรืองแสงเต้นเป็นจังหวะ
 *  MONSTER : ศิลาหินมีอักขระโบราณเรืองแสง (ฟอนต์ภาษาโต๊ะ enchant)
 */
public class CrystalRenderer implements BlockEntityRenderer<SpawnCrystalBlockEntity> {
    private static final ResourceLocation WHITE = new ResourceLocation(IsekaiStatusMod.MOD_ID, "textures/misc/white.png");
    private static final ResourceLocation METAL = new ResourceLocation("minecraft", "textures/block/iron_block.png");
    private static final ResourceLocation STONE = new ResourceLocation("minecraft", "textures/block/polished_deepslate.png");
    private static final Style RUNE_FONT = Style.EMPTY.withFont(new ResourceLocation("minecraft", "alt"));
    private static final int FULL = LightTexture.FULL_BRIGHT;

    private final Font font;

    public CrystalRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(SpawnCrystalBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        float t = (be.getLevel() != null ? be.getLevel().getGameTime() : 0) + partialTick;
        long seed = be.getBlockPos().asLong();
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        switch (be.getCrystalType()) {
            case FANTASY -> renderFantasy(t, ps, buf);
            case DEMON -> renderDemon(t, ps, buf);
            case CYBER -> renderCyber(t, seed, ps, buf, light);
            case MONSTER -> renderMonster(t, seed, ps, buf, light);
        }
        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(SpawnCrystalBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    // ===================== FANTASY =====================
    private void renderFantasy(float t, PoseStack ps, MultiBufferSource buf) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        float bob = Mth.sin(t * 0.05f) * 0.12f;

        ps.pushPose();
        ps.translate(0, bob, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * 0.6f));
        bipyramid(vc, ps.last(), 6, 0.75f, 0.35f, 1.75f, 4.0f, 0xD08A4BFF, 0xD0FF7AD9, 0xE0FFE0FA, true, 0);
        // เปลือกเรืองแสง
        float pulse = 0.5f + 0.5f * Mth.sin(t * 0.08f);
        int a = (int) (40 + 40 * pulse);
        bipyramid(vc, ps.last(), 6, 0.95f, 0.15f, 1.75f, 4.35f, a << 24 | 0xC77DFF, a << 24 | 0xFF9BE6, (a / 2) << 24 | 0xFFFFFF, true, 0);
        ps.popPose();

        // คริสตัลเล็กโคจรรอบ
        for (int i = 0; i < 5; i++) {
            ps.pushPose();
            float ang = t * 1.2f + i * 72f;
            ps.mulPose(Axis.YP.rotationDegrees(ang));
            ps.translate(1.7, 1.3 + 0.5 * Mth.sin(t * 0.07f + i), 0);
            ps.mulPose(Axis.ZP.rotationDegrees(15f));
            ps.mulPose(Axis.YP.rotationDegrees(-ang * 2f));
            bipyramid(vc, ps.last(), 5, 0.17f, -0.45f, 0f, 0.55f, 0xD0B36BFF, 0xE0FF8AE0, 0xF0FFFFFF, true, 0);
            ps.popPose();
        }
    }

    // ===================== DEMON =====================
    private void renderDemon(float t, PoseStack ps, MultiBufferSource buf) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 0.12f)), 6); // จังหวะเต้นเหมือนหัวใจ

        ps.pushPose();
        ps.translate(0, 0.1f * Mth.sin(t * 0.03f), 0);
        ps.mulPose(Axis.YP.rotationDegrees(-t * 0.4f));
        bipyramid(vc, ps.last(), 5, 0.72f, 0.25f, 1.45f, 3.7f, 0xF0300000, 0xF0A0000C, 0xF0FF2A35, true, 0);
        int a = (int) (50 + 90 * beat);
        bipyramid(vc, ps.last(), 5, 0.95f, 0.05f, 1.45f, 4.05f, a << 24 | 0x5A0000, a << 24 | 0xFF0010, (a / 3) << 24 | 0xFF6060, true, 0);
        ps.popPose();

        // หนามแหลมรอบฐาน
        for (int i = 0; i < 7; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * (360f / 7f) + 10f));
            ps.translate(0.55, 0.1, 0);
            ps.mulPose(Axis.ZP.rotationDegrees(-38f - (i % 3) * 8f));
            float len = 0.9f + (i % 3) * 0.35f;
            bipyramid(vc, ps.last(), 4, 0.18f, 0f, 0.2f, len, 0xF0200000, 0xF0800008, 0xF0FF3040, true, 45f);
            ps.popPose();
        }

        // วงออร่ามืดหมุนที่พื้น
        ps.pushPose();
        ps.translate(0, 0.04, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * 1.5f));
        int segs = 24;
        for (int i = 0; i < segs; i++) {
            if (i % 2 == 1) continue;
            float a0 = (float) (i * Math.PI * 2 / segs), a1 = (float) ((i + 1) * Math.PI * 2 / segs);
            float r0 = 1.5f, r1 = 1.85f;
            int col = ((int) (0x70 + 0x60 * beat)) << 24 | 0x8A0010;
            float[] p0 = {Mth.cos(a0) * r0, 0, Mth.sin(a0) * r0}, p1 = {Mth.cos(a1) * r0, 0, Mth.sin(a1) * r0};
            float[] p2 = {Mth.cos(a1) * r1, 0, Mth.sin(a1) * r1}, p3 = {Mth.cos(a0) * r1, 0, Mth.sin(a0) * r1};
            quad(vc, ps.last(), p0, p1, p2, p3, col, FULL, 1, 1);
            quad(vc, ps.last(), p3, p2, p1, p0, col, FULL, 1, 1);
        }
        ps.popPose();
    }

    // ===================== CYBER =====================
    private void renderCyber(float t, long seed, PoseStack ps, MultiBufferSource buf, int light) {
        int lit = Math.max(light, LightTexture.pack(8, 8));
        float half = 0.45f, top = 4.2f;

        // 1) ส่วนเหล็ก (ทึบ)
        VertexConsumer solid = buf.getBuffer(RenderType.entityCutoutNoCull(METAL));
        box(solid, ps.last(), -half, 0, -half, half, top, half, 0xFF7F8C99, lit);
        box(solid, ps.last(), -0.6f, 0, -0.6f, 0.6f, 0.3f, 0.6f, 0xFF5E6A75, lit);
        bipyramid(solid, ps.last(), 4, half * 1.414f, top, top, top + 0.9f, 0xFF8A97A4, 0xFF8A97A4, 0xFFB8C4CF, false, 45f);

        Random rnd = new Random(seed);
        float[] shardAngle = new float[6], shardR = new float[6], shardY = new float[6];
        for (int i = 0; i < 6; i++) {
            shardAngle[i] = i * 60f + rnd.nextFloat() * 20f;
            shardR[i] = 2.0f + rnd.nextFloat() * 1.0f;   // ห่างแท่งใหญ่ไม่เกิน ~3 บล็อก
            shardY[i] = 1.4f + rnd.nextFloat() * 2.2f;
        }
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            shardTransform(ps, t, i, shardAngle[i], shardR[i], shardY[i]);
            bipyramid(solid, ps.last(), 4, 0.17f, -0.55f, 0f, 0.75f, 0xFF6F7B87, 0xFF9AA6B2, 0xFFD0D8E0, false, 45f);
            ps.popPose();
        }

        // 2) ขีดพลังงานเรืองแสง
        VertexConsumer glow = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        int segments = 9;
        float level = (Mth.sin(t * 0.04f) * 0.5f + 0.5f) * segments;
        for (int face = 0; face < 4; face++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(face * 90f));
            for (int s = 0; s < segments; s++) {
                float y0 = 0.5f + s * 0.4f, y1 = y0 + 0.28f;
                float hue = ((t * 0.004f) + s * 0.08f + face * 0.25f) % 1f;
                int rgb = Mth.hsvToRgb(hue, 0.85f, 1f);
                int a = s < level ? 0xE6 : 0x35;
                float z = half + 0.004f;
                float[] p0 = {-0.18f, y0, z}, p1 = {0.18f, y0, z}, p2 = {0.18f, y1, z}, p3 = {-0.18f, y1, z};
                quad(glow, ps.last(), p0, p1, p2, p3, a << 24 | rgb, FULL, 1, 1);
                // ขีดบางด้านข้าง
                float[] q0 = {-0.36f, y0, z}, q1 = {-0.3f, y0, z}, q2 = {-0.3f, y1, z}, q3 = {-0.36f, y1, z};
                quad(glow, ps.last(), q0, q1, q2, q3, 0xA000E5FF, FULL, 1, 1);
                float[] w0 = {0.3f, y0, z}, w1 = {0.36f, y0, z}, w2 = {0.36f, y1, z}, w3 = {0.3f, y1, z};
                quad(glow, ps.last(), w0, w1, w2, w3, 0xA0FF3DF5, FULL, 1, 1);
            }
            ps.popPose();
        }
        // แสงบนยอด
        int pulse = (int) (90 + 80 * (0.5f + 0.5f * Mth.sin(t * 0.15f)));
        bipyramid(glow, ps.last(), 4, 0.75f, top - 0.1f, top, top + 1.2f, pulse << 24 | 0x00E5FF, pulse << 24 | 0x00E5FF, 0x40FFFFFF, true, 45f);
        // เส้นพลังงานบนเศษเหล็ก
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            shardTransform(ps, t, i, shardAngle[i], shardR[i], shardY[i]);
            int rgb = Mth.hsvToRgb(((t * 0.006f) + i / 6f) % 1f, 0.9f, 1f);
            bipyramid(glow, ps.last(), 4, 0.24f, -0.7f, 0f, 0.95f, 0x50000000 | rgb, 0x70000000 | rgb, 0x30000000 | rgb, true, 45f);
            ps.popPose();
        }
    }

    private static void shardTransform(PoseStack ps, float t, int i, float baseAngle, float r, float y) {
        ps.mulPose(Axis.YP.rotationDegrees(baseAngle + t * 0.5f));
        ps.translate(r, y + 0.25f * Mth.sin(t * 0.06f + i * 1.3f), 0);
        ps.mulPose(Axis.ZP.rotationDegrees(20f + 10f * Mth.sin(t * 0.03f + i)));
        ps.mulPose(Axis.YP.rotationDegrees(t * 2f + i * 30f));
    }

    // ===================== MONSTER =====================
    private void renderMonster(float t, long seed, PoseStack ps, MultiBufferSource buf, int light) {
        int lit = Math.max(light, LightTexture.pack(6, 6));
        VertexConsumer solid = buf.getBuffer(RenderType.entityCutoutNoCull(STONE));
        box(solid, ps.last(), -0.95f, 0, -0.95f, 0.95f, 0.2f, 0.95f, 0xFF8A8A8A, lit);      // ฐาน
        box(solid, ps.last(), -0.75f, 0.2f, -0.75f, 0.75f, 0.35f, 0.75f, 0xFF9A9A9A, lit);
        box(solid, ps.last(), -0.55f, 0.35f, -0.3f, 0.55f, 3.6f, 0.3f, 0xFFB0A898, lit);   // ศิลา
        box(solid, ps.last(), -0.62f, 3.6f, -0.36f, 0.62f, 3.82f, 0.36f, 0xFF9A9286, lit); // หัว

        // อักขระโบราณเรืองแสงทั้ง 4 ด้าน
        float glow = 0.6f + 0.4f * Mth.sin(t * 0.06f);
        int r = (int) (255 * glow), g = (int) (180 * glow), b = (int) (40 * glow);
        int color = 0xFF000000 | (r << 16) | (g << 8) | b;
        Random rnd = new Random(seed);
        for (int face = 0; face < 4; face++) {
            boolean wide = face % 2 == 0;
            float depth = wide ? 0.302f : 0.552f;
            int cols = wide ? 6 : 3;
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(face * 90f));
            float s = 0.021f;
            float textWidth = cols * 6 * s;
            ps.translate(-textWidth / 2f, 3.3f, depth);
            ps.scale(s, -s, s);
            Matrix4f m = ps.last().pose();
            for (int line = 0; line < 12; line++) {
                StringBuilder sb = new StringBuilder();
                for (int c = 0; c < cols; c++) sb.append((char) ('a' + rnd.nextInt(26)));
                font.drawInBatch(Component.literal(sb.toString()).withStyle(RUNE_FONT), 0, line * 11.5f, color, false, m, buf,
                        Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
            }
            ps.popPose();
        }
    }

    // ===================== geometry helpers =====================

    /** ปิรามิดคู่ (รูปคริสตัล) N เหลี่ยม: ฐานล่าง yb, เอว ym, ยอด yt */
    private static void bipyramid(VertexConsumer vc, PoseStack.Pose pose, int sides, float r, float yb, float ym, float yt,
                                  int cBottom, int cMid, int cTop, boolean doubleSided, float angleOffsetDeg) {
        float off = angleOffsetDeg * Mth.DEG_TO_RAD;
        float[] top = {0, yt, 0}, bot = {0, yb, 0};
        for (int i = 0; i < sides; i++) {
            float a0 = off + (float) (i * Math.PI * 2 / sides), a1 = off + (float) ((i + 1) * Math.PI * 2 / sides);
            float[] p0 = {Mth.cos(a0) * r, ym, Mth.sin(a0) * r};
            float[] p1 = {Mth.cos(a1) * r, ym, Mth.sin(a1) * r};
            tri(vc, pose, p1, p0, top, cMid, cMid, cTop);
            if (yb < ym) tri(vc, pose, p0, p1, bot, cMid, cMid, cBottom);
            if (doubleSided) {
                tri(vc, pose, p0, p1, top, cMid, cMid, cTop);
                if (yb < ym) tri(vc, pose, p1, p0, bot, cMid, cMid, cBottom);
            }
        }
    }

    private static void box(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, int argb, int light) {
        float w = x1 - x0, h = y1 - y0, d = z1 - z0;
        quad(vc, pose, new float[]{x0, y0, z1}, new float[]{x1, y0, z1}, new float[]{x1, y1, z1}, new float[]{x0, y1, z1}, argb, light, w, h); // +Z
        quad(vc, pose, new float[]{x1, y0, z0}, new float[]{x0, y0, z0}, new float[]{x0, y1, z0}, new float[]{x1, y1, z0}, argb, light, w, h); // -Z
        quad(vc, pose, new float[]{x1, y0, z1}, new float[]{x1, y0, z0}, new float[]{x1, y1, z0}, new float[]{x1, y1, z1}, argb, light, d, h); // +X
        quad(vc, pose, new float[]{x0, y0, z0}, new float[]{x0, y0, z1}, new float[]{x0, y1, z1}, new float[]{x0, y1, z0}, argb, light, d, h); // -X
        quad(vc, pose, new float[]{x0, y1, z1}, new float[]{x1, y1, z1}, new float[]{x1, y1, z0}, new float[]{x0, y1, z0}, argb, light, w, d); // +Y
        quad(vc, pose, new float[]{x0, y0, z0}, new float[]{x1, y0, z0}, new float[]{x1, y0, z1}, new float[]{x0, y0, z1}, argb, light, w, d); // -Y
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float[] a, float[] b, float[] c, float[] d, int argb, int light, float uMax, float vMax) {
        Vector3f n = normal(a, b, c);
        vertex(vc, pose, a, argb, 0, vMax, light, n);
        vertex(vc, pose, b, argb, uMax, vMax, light, n);
        vertex(vc, pose, c, argb, uMax, 0, light, n);
        vertex(vc, pose, d, argb, 0, 0, light, n);
    }

    /** สามเหลี่ยม = quad ที่จุดสุดท้ายซ้ำกัน */
    private static void tri(VertexConsumer vc, PoseStack.Pose pose, float[] a, float[] b, float[] c, int ca, int cb, int cc) {
        Vector3f n = normal(a, b, c);
        vertex(vc, pose, a, ca, 0, 1, FULL, n);
        vertex(vc, pose, b, cb, 1, 1, FULL, n);
        vertex(vc, pose, c, cc, 0.5f, 0, FULL, n);
        vertex(vc, pose, c, cc, 0.5f, 0, FULL, n);
    }

    private static Vector3f normal(float[] a, float[] b, float[] c) {
        Vector3f u = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
        Vector3f v = new Vector3f(c[0] - a[0], c[1] - a[1], c[2] - a[2]);
        Vector3f n = u.cross(v);
        if (n.lengthSquared() < 1.0e-8f) return new Vector3f(0, 1, 0);
        return n.normalize();
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float[] p, int argb, float u, float v, int light, Vector3f n) {
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        vc.vertex(m, p[0], p[1], p[2])
                .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(nm, n.x(), n.y(), n.z())
                .endVertex();
    }
}
