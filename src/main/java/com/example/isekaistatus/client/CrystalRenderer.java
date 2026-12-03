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
 * คริสตัลจุดเกิด 4 โลก — โมเดลปั้นใน Blender (OBJ) แยกเป็น 4 ชิ้น
 *  base       : ตัวฐาน (รับแสงตามโลก)
 *  glow       : ส่วนเรืองแสงของฐาน (สว่างตลอด)
 *  float      : ชิ้นลอย (หมุน + ลอยขึ้นลง)
 *  floatglow  : ชิ้นลอยที่เรืองแสง
 */
public class CrystalRenderer implements BlockEntityRenderer<SpawnCrystalBlockEntity> {
    public static final List<String> PARTS = List.of("base", "glow", "float", "floatglow");
    private static final int FULL = LightTexture.FULL_BRIGHT;

    public CrystalRenderer(BlockEntityRendererProvider.Context ctx) {}

    public static ResourceLocation model(CrystalType type, String part) {
        return new ResourceLocation(IsekaiStatusMod.MOD_ID, "block/crystal/crystal_" + type.id + "_" + part);
    }

    /** ความสูงจุดหมุนของชิ้นลอย, ระยะลอยขึ้นลง, ความเร็วหมุน (องศา/tick) */
    private static float[] motion(CrystalType t) {
        return switch (t) {
            case CYBER -> new float[]{2.5f, 0.03f, 1.6f};
            case FANTASY -> new float[]{2.4f, 0.10f, 0.9f};
            case DEMON -> new float[]{2.8f, 0.08f, 0.6f};
            case MONSTER -> new float[]{2.95f, 0.12f, 1.2f};
        };
    }

    @Override
    public void render(SpawnCrystalBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        CrystalType type = be.getCrystalType();
        float t = (be.getLevel() != null ? be.getLevel().getGameTime() : 0) + partialTick;
        float phase = (be.getBlockPos().asLong() % 997) * 0.37f;
        VertexConsumer vc = buf.getBuffer(Sheets.translucentCullBlockSheet());

        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        draw(model(type, "base"), ps, vc, light);
        draw(model(type, "glow"), ps, vc, FULL);

        float[] m = motion(type);
        ps.pushPose();
        ps.translate(0, m[0] + Mth.sin((t + phase) * 0.06f) * m[1], 0);
        ps.mulPose(Axis.YP.rotationDegrees((t + phase) * m[2]));
        if (type == CrystalType.MONSTER) ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.03f) * 8f));
        ps.translate(0, -m[0], 0);
        draw(model(type, "float"), ps, vc, light);
        draw(model(type, "floatglow"), ps, vc, FULL);
        ps.popPose();
        ps.popPose();
    }

    private static void draw(ResourceLocation id, PoseStack ps, VertexConsumer vc, int light) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(id);
        if (model == null || model == mc.getModelManager().getMissingModel()) return;
        mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), vc, null, model, 1f, 1f, 1f, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.translucent());
    }

    @Override
    public boolean shouldRenderOffScreen(SpawnCrystalBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 128; }
}
