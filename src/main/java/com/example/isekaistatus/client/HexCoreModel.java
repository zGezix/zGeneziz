package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Arena Core (โฉมใหม่) — หกเหลี่ยมไซไฟหลายชั้น วาดด้วยโค้ด
 *  ฐานหกเหลี่ยมเข้ม · กำแพงหกเหลี่ยมชั้นใน มีเสาไฟตามมุม · ผลึกพลังงานลอยหมุนตรงกลาง
 *  วงนอก 6 ชิ้น 2 ชั้นซ้อน + ครีบแหลม 3 อัน · วงแหวนแสงลอยด้านบนหมุนสวน
 * ขนาดประมาณ 1 บล็อก ฐานที่ y = 0 จุดกลางที่ x = z = 0
 */
public final class HexCoreModel {
    private static final ResourceLocation METAL = new ResourceLocation("minecraft", "textures/block/iron_block.png");
    private static final ResourceLocation WHITE = new ResourceLocation(IsekaiStatusMod.MOD_ID, "textures/misc/white.png");
    private static final int FULL = LightTexture.FULL_BRIGHT;

    /**
     * @param time   เวลา (tick) ใช้หมุน/กะพริบ
     * @param spin   ตัวคูณความเร็วหมุน
     * @param unfold 0 = หุบ, 1 = กางเต็ม
     * @param glow   ความสว่างไฟ 0..1+
     */
    public static void render(PoseStack ps, MultiBufferSource buf, int light, float time, float spin, float unfold, float glow) {
        float rot = time * spin;
        float out = 0.48f + unfold * 0.16f;
        float lift = unfold * 0.05f;

        // ================= โลหะ =================
        VertexConsumer m = buf.getBuffer(RenderType.entityCutoutNoCull(METAL));
        // ฐานหกเหลี่ยม
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f));
            box(m, ps, -0.24f, 0f, 0.02f, 0.24f, 0.05f, 0.40f, 0xFF3A3F47, light);
            ps.popPose();
        }
        // กำแพงชั้นใน (หมุนช้า)
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f - rot * 0.4f));
            ps.translate(0, 0, 0.26);
            box(m, ps, -0.15f, 0.05f, -0.05f, 0.15f, 0.40f, 0.05f, 0xFF646B75, light);
            box(m, ps, -0.165f, 0.40f, -0.065f, 0.165f, 0.44f, 0.065f, 0xFF8B939D, light);   // ขอบบน
            box(m, ps, -0.165f, 0.05f, -0.065f, 0.165f, 0.09f, 0.065f, 0xFF4A5059, light);   // ขอบล่าง
            ps.popPose();
        }
        // วงนอก 6 ชิ้น 2 ชั้น
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f + 30f + rot));
            ps.translate(0, lift * (i % 2 == 0 ? 1 : 2), out);
            box(m, ps, -0.25f, 0.02f, -0.08f, 0.25f, 0.16f, 0.08f, 0xFF555C66, light);
            box(m, ps, -0.21f, 0.16f, -0.06f, 0.21f, 0.24f, 0.05f, 0xFF7A828C, light);
            box(m, ps, -0.27f, 0.06f, 0.08f, -0.18f, 0.12f, 0.10f, 0xFF3E434B, light);       // ปลายชิ้น
            box(m, ps, 0.18f, 0.06f, 0.08f, 0.27f, 0.12f, 0.10f, 0xFF3E434B, light);
            if (i % 2 == 0) wedge(m, ps, 0.13f, 0.12f, 0.30f, 0xFF6A717B, light);
            ps.popPose();
        }

        // ================= ไฟเรือง =================
        VertexConsumer e = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        float g = Mth.clamp(glow, 0f, 1.5f);
        int white = argb(Math.min(1f, g), 0xEAFBFF), cyan = argb(Math.min(1f, g * 0.85f), 0x5CCBFF), soft = argb(Math.min(1f, g * 0.35f), 0x6FD3FF);
        for (int i = 0; i < 6; i++) {
            // เสาไฟตามมุมกำแพงใน + แถบกลาง
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f - rot * 0.4f));
            ps.translate(0, 0, 0.26);
            box(e, ps, -0.155f, 0.09f, -0.058f, -0.135f, 0.40f, -0.052f, white, FULL);
            box(e, ps, -0.13f, 0.22f, -0.058f, 0.13f, 0.25f, -0.052f, cyan, FULL);
            box(e, ps, -0.12f, 0.441f, -0.02f, 0.12f, 0.446f, 0.02f, white, FULL);
            ps.popPose();
            // เส้นไฟวงนอก
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f + 30f + rot));
            ps.translate(0, lift * (i % 2 == 0 ? 1 : 2), out);
            box(e, ps, -0.20f, 0.241f, -0.012f, 0.20f, 0.247f, 0.012f, white, FULL);
            box(e, ps, -0.23f, 0.07f, 0.081f, 0.23f, 0.10f, 0.084f, cyan, FULL);
            ps.popPose();
        }
        // ผลึกพลังงานตรงกลาง (ลอยขึ้นลง + หมุน + เต้น)
        ps.pushPose();
        float bob = 0.03f * Mth.sin(time * 0.12f);
        ps.translate(0, 0.30 + bob + unfold * 0.08f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(time * 4f));
        float pulse = 0.85f + 0.15f * Mth.sin(time * 0.3f);
        bipyramid(e, ps, 6, 0.09f * pulse, -0.16f, 0f, 0.16f, argb(Math.min(1f, g), 0xF2FDFF), argb(Math.min(1f, g), 0x7FDBFF));
        bipyramid(e, ps, 6, 0.15f * pulse, -0.24f, 0f, 0.24f, soft, soft);
        ps.popPose();
        // วงแหวนแสงลอยด้านบน
        ps.pushPose();
        ps.translate(0, 0.62 + unfold * 0.12f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-rot * 1.6f));
        for (int i = 0; i < 12; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 30f));
            ps.translate(0, 0, 0.30 + unfold * 0.1f);
            box(e, ps, -0.05f, -0.006f, -0.006f, 0.05f, 0.006f, 0.006f, i % 3 == 0 ? white : cyan, FULL);
            ps.popPose();
        }
        ps.popPose();
        // แสงพื้นในช่องกลาง
        box(e, ps, -0.2f, 0.051f, -0.2f, 0.2f, 0.06f, 0.2f, soft, FULL);
    }

    /** เศษผลึก (ตอนคริสตัลสนามแตก) */
    public static void shard(PoseStack ps, MultiBufferSource buf, float glow) {
        VertexConsumer e = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        bipyramid(e, ps, 4, 0.06f, -0.12f, 0f, 0.14f, argb(glow, 0xEAFBFF), argb(glow, 0x4FB8FF));
        bipyramid(e, ps, 4, 0.10f, -0.17f, 0f, 0.19f, argb(0.25f * glow, 0x6FD3FF), argb(0.2f * glow, 0x2A7BFF));
    }

    /** คริสตัลสนาม (ไอเทมจัดการสนาม): ผลึกฟ้า + เปลือกเรือง + วงแหวนโคจร 2 วง */
    public static void crystal(PoseStack ps, MultiBufferSource buf, float time, float glow) {
        VertexConsumer e = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(time * 3f));
        bipyramid(e, ps, 6, 0.14f, -0.30f, 0.02f, 0.34f, argb(glow, 0xEAFBFF), argb(glow, 0x4FB8FF));
        bipyramid(e, ps, 6, 0.22f, -0.40f, 0.02f, 0.46f, argb(0.25f * glow, 0x6FD3FF), argb(0.2f * glow, 0x2A7BFF));
        ps.popPose();
        for (int ring = 0; ring < 2; ring++) {
            ps.pushPose();
            ps.mulPose(Axis.ZP.rotationDegrees(ring == 0 ? 20f : -25f));
            ps.mulPose(Axis.YP.rotationDegrees(time * (ring == 0 ? 5f : -4f)));
            int col = argb(glow * 0.9f, ring == 0 ? 0xB8ECFF : 0x5CCBFF);
            for (int i = 0; i < 16; i++) {
                if (i % 4 == 3) continue;
                ps.pushPose();
                ps.mulPose(Axis.YP.rotationDegrees(i * 22.5f));
                ps.translate(0, 0, 0.32 + ring * 0.05);
                box(e, ps, -0.05f, -0.005f, -0.005f, 0.05f, 0.005f, 0.005f, col, FULL);
                ps.popPose();
            }
            ps.popPose();
        }
    }

    /** เศษผลึก (ตอนคริสตัลสนามแตก) */
    public static void shard(PoseStack ps, MultiBufferSource buf, float glow) {
        VertexConsumer e = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        bipyramid(e, ps, 4, 0.06f, -0.12f, 0f, 0.14f, argb(glow, 0xEAFBFF), argb(glow, 0x4FB8FF));
        bipyramid(e, ps, 4, 0.10f, -0.17f, 0f, 0.19f, argb(0.25f * glow, 0x6FD3FF), argb(0.2f * glow, 0x2A7BFF));
    }

    /** ชิ้นส่วนเศษ (ใช้ตอนระเบิด) */
    public static void fragment(PoseStack ps, MultiBufferSource buf, int light, float glow) {
        VertexConsumer m = buf.getBuffer(RenderType.entityCutoutNoCull(METAL));
        box(m, ps, -0.12f, -0.04f, -0.06f, 0.12f, 0.04f, 0.06f, 0xFF5E656F, light);
        box(m, ps, -0.09f, 0.04f, -0.04f, 0.09f, 0.06f, 0.03f, 0xFF808892, light);
        VertexConsumer e = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        box(e, ps, -0.10f, 0.061f, -0.008f, 0.10f, 0.066f, 0.008f, argb(Mth.clamp(glow, 0, 1), 0xEAFBFF), FULL);
    }

    /** แสงวาบตอนระเบิด */
    public static void flash(PoseStack ps, MultiBufferSource buf, float size, float alpha) {
        VertexConsumer e = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        bipyramid(e, ps, 10, size, -size, 0, size, argb(alpha, 0xFFFFFF), argb(alpha * 0.8f, 0x8FE0FF));
        bipyramid(e, ps, 10, size * 1.6f, -size * 1.6f, 0, size * 1.6f, argb(alpha * 0.35f, 0x4FC3F7), argb(alpha * 0.25f, 0x4FC3F7));
    }

    private static int argb(float a, int rgb) {
        return (Mth.clamp((int) (a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static void bipyramid(VertexConsumer vc, PoseStack ps, int sides, float r, float yb, float ym, float yt, int cTip, int cMid) {
        PoseStack.Pose p = ps.last();
        float[] top = {0, yt, 0}, bot = {0, yb, 0};
        for (int i = 0; i < sides; i++) {
            float a0 = (float) (i * Math.PI * 2 / sides), a1 = (float) ((i + 1) * Math.PI * 2 / sides);
            float[] p0 = {Mth.cos(a0) * r, ym, Mth.sin(a0) * r}, p1 = {Mth.cos(a1) * r, ym, Mth.sin(a1) * r};
            quad(vc, p, p1, p0, top, top, cMid, FULL);
            quad(vc, p, p0, p1, top, top, cTip, FULL);
            quad(vc, p, p0, p1, bot, bot, cMid, FULL);
            quad(vc, p, p1, p0, bot, bot, cTip, FULL);
        }
    }

    private static void wedge(VertexConsumer vc, PoseStack ps, float w, float h, float len, int color, int light) {
        PoseStack.Pose p = ps.last();
        float z0 = 0.08f, z1 = 0.08f + len;
        float[] l0 = {-w, 0.02f, z0}, r0 = {w, 0.02f, z0}, t0 = {0, h + 0.02f, z0}, tip = {0, 0.06f, z1};
        quad(vc, p, l0, r0, tip, tip, color, light);
        quad(vc, p, r0, t0, tip, tip, color, light);
        quad(vc, p, t0, l0, tip, tip, color, light);
    }

    static void box(VertexConsumer vc, PoseStack ps, float x0, float y0, float z0, float x1, float y1, float z1, int argb, int light) {
        PoseStack.Pose p = ps.last();
        quad(vc, p, new float[]{x0, y0, z1}, new float[]{x1, y0, z1}, new float[]{x1, y1, z1}, new float[]{x0, y1, z1}, argb, light);
        quad(vc, p, new float[]{x1, y0, z0}, new float[]{x0, y0, z0}, new float[]{x0, y1, z0}, new float[]{x1, y1, z0}, argb, light);
        quad(vc, p, new float[]{x1, y0, z1}, new float[]{x1, y0, z0}, new float[]{x1, y1, z0}, new float[]{x1, y1, z1}, argb, light);
        quad(vc, p, new float[]{x0, y0, z0}, new float[]{x0, y0, z1}, new float[]{x0, y1, z1}, new float[]{x0, y1, z0}, argb, light);
        quad(vc, p, new float[]{x0, y1, z1}, new float[]{x1, y1, z1}, new float[]{x1, y1, z0}, new float[]{x0, y1, z0}, argb, light);
        quad(vc, p, new float[]{x0, y0, z0}, new float[]{x1, y0, z0}, new float[]{x1, y0, z1}, new float[]{x0, y0, z1}, argb, light);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p, float[] a, float[] b, float[] c, float[] d, int argb, int light) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6f) { nx = 0; ny = 1; nz = 0; } else { nx /= len; ny /= len; nz /= len; }
        Matrix4f m = p.pose();
        Matrix3f n = p.normal();
        float[][] pts = {a, b, c, d};
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) {
            vc.vertex(m, pts[i][0], pts[i][1], pts[i][2])
                    .color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255)
                    .uv(uv[i][0], uv[i][1]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        }
    }

    private HexCoreModel() {}
}
