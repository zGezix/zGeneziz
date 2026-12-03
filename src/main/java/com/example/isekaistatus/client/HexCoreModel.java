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
 * โมเดล Arena Core แบบหกเหลี่ยมซ้อน 2 ชั้น (ตามรูปตัวอย่าง) วาดด้วยโค้ด
 * ชั้นในหกเหลี่ยมสูง + ชั้นนอกแยกเป็น 6 ชิ้นมีช่องว่าง + ครีบแหลม 3 อัน + เส้นไฟขาวฟ้าเรือง
 * ขนาดประมาณ 1 บล็อก ฐานอยู่ที่ y = 0 จุดกลางที่ x = z = 0
 */
public final class HexCoreModel {
    private static final ResourceLocation METAL = new ResourceLocation("minecraft", "textures/block/iron_block.png");
    private static final ResourceLocation WHITE = new ResourceLocation(IsekaiStatusMod.MOD_ID, "textures/misc/white.png");

    /**
     * @param spin   องศาหมุนของวงนอก
     * @param unfold 0 = หุบ, 1 = กางเต็ม (วงนอกขยายออก + ยกขึ้น)
     * @param glow   ความสว่างเส้นไฟ 0..1
     */
    public static void render(PoseStack ps, MultiBufferSource buf, int light, float spin, float unfold, float glow) {
        // ---- โลหะ ----
        VertexConsumer metal = buf.getBuffer(RenderType.entityCutoutNoCull(METAL));
        // ชั้นใน 6 ชิ้น (หกเหลี่ยมสูง ตรงกลางเป็นช่อง)
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f - spin * 0.5f));
            ps.translate(0, 0, 0.27);
            box(metal, ps, -0.16f, 0f, -0.06f, 0.16f, 0.30f, 0.06f, 0xFF6A717A, light);
            box(metal, ps, -0.17f, 0.30f, -0.07f, 0.17f, 0.34f, 0.07f, 0xFF888F98, light);
            ps.popPose();
        }
        // ชั้นนอก 6 ชิ้นแยกกัน
        float out = 0.50f + unfold * 0.14f;
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f + 30f + spin));
            ps.translate(0, unfold * 0.06f * (i % 2), out);
            box(metal, ps, -0.24f, 0f, -0.07f, 0.24f, 0.17f, 0.07f, 0xFF5C636C, light);
            box(metal, ps, -0.22f, 0.17f, -0.06f, 0.22f, 0.20f, 0.05f, 0xFF7E858F, light);
            if (i % 2 == 0) { // ครีบแหลมด้านนอก
                wedge(metal, ps, 0.12f, 0.07f, 0.24f, 0xFF6E757E, light);
            }
            ps.popPose();
        }

        // ---- เส้นไฟเรือง ----
        VertexConsumer em = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        int a = (int) (Mth.clamp(glow, 0f, 1f) * 255);
        int stripe = (a << 24) | 0xE8FBFF, blue = ((a * 3 / 4) << 24) | 0x7FD6FF;
        for (int i = 0; i < 6; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f - spin * 0.5f));
            ps.translate(0, 0, 0.27);
            box(em, ps, -0.15f, 0.08f, -0.065f, 0.15f, 0.22f, -0.061f, stripe, LightTexture.FULL_BRIGHT); // ด้านในหกเหลี่ยม (ช่องกลางสว่าง)
            ps.popPose();

            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(i * 60f + 30f + spin));
            ps.translate(0, unfold * 0.06f * (i % 2), out);
            box(em, ps, -0.20f, 0.201f, -0.015f, 0.20f, 0.206f, 0.015f, stripe, LightTexture.FULL_BRIGHT); // เส้นบน
            box(em, ps, -0.22f, 0.05f, 0.071f, 0.22f, 0.08f, 0.074f, blue, LightTexture.FULL_BRIGHT);    // เส้นด้านนอก
            ps.popPose();
        }
        // แสงกลางช่อง
        box(em, ps, -0.18f, 0.02f, -0.18f, 0.18f, 0.04f, 0.18f, ((a / 2) << 24) | 0xBFF3FF, LightTexture.FULL_BRIGHT);
    }

    private static void wedge(VertexConsumer vc, PoseStack ps, float w, float h, float len, int color, int light) {
        PoseStack.Pose p = ps.last();
        float z0 = 0.07f, z1 = 0.07f + len;
        float[] l0 = {-w, 0, z0}, r0 = {w, 0, z0}, t0 = {0, h, z0}, tip = {0, h * 0.3f, z1};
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
