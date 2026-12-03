package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.spawn.CrystalType;
import com.example.isekaistatus.spawn.SpawnCrystalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.model.data.ModelData;

import java.util.List;

/**
 * คริสตัลจุดเกิด 4 โลก — โมเดลปั้นใน Blender (OBJ) แยกชิ้นตามอนิเมชั่น
 * ชิ้นที่ชื่อมีคำว่า glow จะสว่างตลอด (full bright)
 */
public class CrystalRenderer implements BlockEntityRenderer<SpawnCrystalBlockEntity> {
    /** ทุกชิ้นที่ต้องโหลด (crystal_<type>_<part>) */
    public static final List<String> MODELS = List.of(
            "cyber_base", "cyber_glass", "cyber_glow", "cyber_floatglow", "cyber_spin_glow", "cyber_spin2_glow", "cyber_holo_glow",
            "cyber_halo_glow", "cyber_scan_glow", "cyber_bead_glow",
            "fantasy_base", "fantasy_glow", "fantasy_floatglow", "fantasy_tips_glow", "fantasy_orbit_glow",
            "fantasy_rings_glow", "fantasy_runes_glow", "fantasy_hex_glow", "fantasy_motes_glow",
            "demon_base", "demon_glow", "demon_float", "demon_floatglow", "demon_wingL", "demon_wingR",
            "demon_pillarL", "demon_pillarR", "demon_runes_glow",
            "monster_base", "monster_glow", "monster_floatglow", "monster_tendrils", "monster_beam_glow", "monster_circle_glow");
    private static final int FULL = LightTexture.FULL_BRIGHT;

    public CrystalRenderer(BlockEntityRendererProvider.Context ctx) {}

    public static ResourceLocation model(String name) {
        return new ResourceLocation(IsekaiStatusMod.MOD_ID, "block/crystal/crystal_" + name);
    }

    // ---- per-frame state ----
    private PoseStack ps;
    private MultiBufferSource bufs;
    private int light;
    private String id;

    @Override
    public void render(SpawnCrystalBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buf, int packedLight, int overlay) {
        CrystalType type = be.getCrystalType();
        ps = poseStack; light = packedLight; id = type.id;
        bufs = buf;
        float t = (be.getLevel() != null ? be.getLevel().getGameTime() % 240000L : 0) + partialTick
                + (be.getBlockPos().asLong() % 997) * 0.37f;

        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        part("base", 1f);
        part("glass", 1f);
        part("glow", 0.82f + 0.18f * Mth.sin(t * 0.08f));
        // ไกลเกิน 32 บล็อก: เห็นแค่ฐาน ไม่ต้องวาดชิ้นที่ขยับ (ประหยัด FPS)
        net.minecraft.world.phys.Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (cam.distanceToSqr(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 2, be.getBlockPos().getZ() + 0.5) > 32 * 32) {
            ps.popPose();
            return;
        }
        switch (type) {
            case CYBER -> cyber(t);
            case FANTASY -> fantasy(t);
            case DEMON -> demon(t);
            case MONSTER -> monster(t);
        }
        ps.popPose();
    }

    // ===================== CYBER =====================
    private void cyber(float t) {
        // เกลียว DNA กลางแคปซูล หมุน + ลอยเบาๆ
        floating(2.5f, t, 0.03f, 1.6f, "floatglow");
        // ขีดไฟรอบฐาน หมุนสวนกัน
        spinY(0, t * 2.0f, () -> part("spin_glow", 1f));
        ps.pushPose(); ps.translate(0, 3.97, 0); ps.mulPose(Axis.YP.rotationDegrees(-t * 3f)); ps.translate(0, -3.97, 0);
        part("spin2_glow", 1f); ps.popPose();
        // จอโฮโลแกรมลอยวนรอบแคปซูล + กระตุกแบบ glitch
        float glitch = hash((int) (t / 2)) ;
        if (glitch > 0.1f) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(t * 0.8f));
            if (glitch < 0.22f) ps.translate((glitch - 0.16f) * 0.6f, 0, 0);
            ps.translate(0, Mth.sin(t * 0.05f) * 0.05f, 0);
            part("holo_glow", glitch < 0.22f ? 0.55f : 0.85f + 0.15f * Mth.sin(t * 0.7f));
            ps.popPose();
        }
        // วงแหวนบนยอด หมุน + เอียงโคลง
        ps.pushPose(); ps.translate(0, 4.65, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * 2.5f));
        ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.04f) * 10f));
        ps.translate(0, -4.65, 0); part("halo_glow", 1f); ps.popPose();
        // แถบสแกนวิ่งขึ้นลงในแคปซูล
        float s = (Mth.sin(t * 0.035f) + 1f) * 0.5f;
        ps.pushPose(); ps.translate(0, 1.25 + s * 2.4, 0); part("scan_glow", 0.6f + 0.4f * Mth.sin(t * 0.3f)); ps.popPose();
        // แสงวิ่งขึ้นตามเสา 4 ต้น (2 ระลอก)
        for (int i = 0; i < 2; i++) {
            float f = frac(t * 0.012f + i * 0.5f);
            ps.pushPose(); ps.translate(0, 1.2 + f * 2.5, 0); part("bead_glow", 0.4f + 0.6f * Mth.sin(f * Mth.PI)); ps.popPose();
        }
    }

    // ===================== FANTASY =====================
    private void fantasy(float t) {
        floating(2.4f, t, 0.10f, 0.9f, "floatglow");
        // ผลึกเล็กโคจรรอบคริสตัลหลัก (สวนทาง) + ขึ้นลง
        ps.pushPose(); ps.translate(0, Mth.sin(t * 0.07f) * 0.12f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-t * 1.8f)); part("orbit_glow", 1f); ps.popPose();
        // วงแหวนเวทย์สองวงเอียงหมุน
        ps.pushPose(); ps.translate(0, 2.4, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * 1.2f));
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.03f) * 14f));
        ps.translate(0, -2.4, 0); part("rings_glow", 1f); ps.popPose();
        // อักษรรูนบนพื้น + ดาวหกแฉก หมุนช้าสวนกัน
        spinY(0, t * 0.5f, () -> part("runes_glow", 1f));
        spinY(0, -t * 0.35f, () -> part("hex_glow", 0.7f + 0.3f * Mth.sin(t * 0.05f)));
        // ปลายเสาเรืองแสงเป็นจังหวะ
        part("tips_glow", 0.55f + 0.45f * (0.5f + 0.5f * Mth.sin(t * 0.12f)));
        // ละอองแสงลอยขึ้นวนเป็นเกลียว (3 ระลอก)
        for (int i = 0; i < 3; i++) {
            float f = frac(t * 0.006f + i / 3f);
            float sc = 0.35f + 0.65f * Mth.sin(f * Mth.PI);
            ps.pushPose();
            ps.translate(0, 0.3 + f * 2.8, 0);
            ps.mulPose(Axis.YP.rotationDegrees(t * 1.5f + i * 40));
            ps.scale(sc, 1, sc);
            part("motes_glow", 1f);
            ps.popPose();
        }
    }

    // ===================== DEMON / GOD =====================
    private void demon(float t) {
        floating(2.8f, t, 0.08f, 0.6f, "float", "floatglow");
        // ปีกขยับ (ปีกขนนกขวา / ปีกค้างคาวซ้าย)
        float flap = Mth.sin(t * 0.06f) * 14f + Mth.sin(t * 0.17f) * 2f;
        hinge(0.3f, -0.3f, -flap, () -> part("wingR", 1f));
        hinge(-0.3f, -0.3f, flap, () -> part("wingL", 1f));
        // เสาแตกครึ่ง แยกออกเผยแสงตรงกลาง แล้วประกบกลับ
        float open = Math.max(0, Mth.sin(t * 0.025f)) * 0.14f;
        ps.pushPose(); ps.translate(open, 0, 0); part("pillarR", 1f); ps.popPose();
        ps.pushPose(); ps.translate(-open, 0, 0); part("pillarL", 1f); ps.popPose();
        // วงตราบนพื้นหมุน
        spinY(0, t * 0.6f, () -> part("runes_glow", 0.75f + 0.25f * Mth.sin(t * 0.09f)));
    }

    // ===================== MONSTER =====================
    private void monster(float t) {
        // ลูกบาศก์แดงลอย หมุน + เอียง
        ps.pushPose();
        ps.translate(0, 2.95 + Mth.sin(t * 0.06f) * 0.12f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * 1.2f));
        ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.03f) * 8f));
        ps.translate(0, -2.95, 0);
        part("floatglow", 1f);
        ps.popPose();
        // หนวดบิดตัวไปมา
        ps.pushPose(); ps.translate(0, 0.25, 0);
        ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.04f) * 12f));
        ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.07f + 1f) * 4f));
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.055f + 2f) * 4f));
        ps.translate(0, -0.25, 0); part("tendrils", 1f); ps.popPose();
        // วงเวทย์แดงหมุน
        spinY(0, t * 1.2f, () -> part("circle_glow", 1f));
        // ลำแสงเต้นเป็นจังหวะหัวใจ
        float beat = heartbeat(t);
        ps.pushPose(); ps.scale(1f + beat * 1.2f, 1f, 1f + beat * 1.2f);
        part("beam_glow", 0.6f + 0.4f * beat); ps.popPose();
    }

    // ===================== helpers =====================
    private void floating(float pivot, float t, float bob, float speed, String... parts) {
        ps.pushPose();
        ps.translate(0, pivot + Mth.sin(t * 0.06f) * bob, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * speed));
        ps.translate(0, -pivot, 0);
        for (String p : parts) part(p, 1f);
        ps.popPose();
    }

    private void spinY(float y, float deg, Runnable r) {
        ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(deg)); r.run(); ps.popPose();
    }

    private void hinge(float x, float z, float deg, Runnable r) {
        ps.pushPose(); ps.translate(x, 0, z); ps.mulPose(Axis.YP.rotationDegrees(deg)); ps.translate(-x, 0, -z); r.run(); ps.popPose();
    }

    private static float heartbeat(float t) {
        float f = frac(t / 40f);
        float a = Math.max(0, 1 - Math.abs(f - 0.1f) * 12f);
        float b = Math.max(0, 1 - Math.abs(f - 0.3f) * 12f) * 0.7f;
        return Math.max(a, b);
    }

    private static float frac(float v) { return v - Mth.floor(v); }

    private static float hash(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff;
    }

    private void part(String name, float bright) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(model(id + "_" + name));
        if (model == null || model == mc.getModelManager().getMissingModel()) return;
        boolean glow = name.contains("glow");
        float c = Mth.clamp(bright, 0f, 1f);
        // ทึบ = solid, เรืองแสง = cutout (ไม่ต้องเรียงลำดับความลึกทุกเฟรม), แก้วเท่านั้นที่ใช้ translucent
        VertexConsumer vc = bufs.getBuffer(name.equals("glass") ? Sheets.translucentCullBlockSheet()
                : glow ? Sheets.cutoutBlockSheet() : Sheets.solidBlockSheet());
        mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), vc, null, model, c, c, c,
                glow ? FULL : light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    @Override
    public boolean shouldRenderOffScreen(SpawnCrystalBlockEntity be) { return false; }

    @Override
    public int getViewDistance() { return 96; }
}
