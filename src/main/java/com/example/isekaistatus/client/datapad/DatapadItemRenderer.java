package com.example.isekaistatus.client.datapad;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.client.HexCoreModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Datapad 3D: แผ่นกระจกใสขอบงอ + บล็อกปุ่มสีเทาเข้มด้านขวา */
public class DatapadItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WHITE = new ResourceLocation(IsekaiStatusMod.MOD_ID, "textures/misc/white.png");
    private static DatapadItemRenderer instance;

    public static DatapadItemRenderer get() {
        if (instance == null) instance = new DatapadItemRenderer();
        return instance;
    }

    private DatapadItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        float t = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + Minecraft.getInstance().getFrameTime();
        int full = LightTexture.FULL_BRIGHT;
        ps.pushPose();
        VertexConsumer solid = buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        // บล็อกควบคุม
        HexCoreModel.box(solid, ps, 0.66f, 0.30f, 0.44f, 0.92f, 0.70f, 0.56f, 0xFF242A31, light);
        HexCoreModel.box(solid, ps, 0.655f, 0.32f, 0.45f, 0.665f, 0.68f, 0.55f, 0xFF15191E, light);
        for (float z : new float[]{0.435f, 0.561f}) {
            float zz = z < 0.5f ? z - 0.004f : z;
            HexCoreModel.box(solid, ps, 0.69f, 0.60f, zz, 0.76f, 0.65f, zz + 0.004f, 0xFF3A424C, light);
            HexCoreModel.box(solid, ps, 0.80f, 0.60f, zz, 0.87f, 0.65f, zz + 0.004f, 0xFF3A424C, light);
            HexCoreModel.box(solid, ps, 0.75f, 0.42f, zz, 0.83f, 0.54f, zz + 0.004f, 0xFF30373F, light);
            HexCoreModel.box(solid, ps, 0.70f, 0.33f, zz, 0.78f, 0.38f, zz + 0.004f, 0xFF0B0D10, light);
        }
        // แผ่นกระจก + ขอบงอบน/ล่าง
        HexCoreModel.box(solid, ps, 0.06f, 0.31f, 0.488f, 0.10f, 0.69f, 0.512f, 0xFF39424D, light);
        VertexConsumer glow = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        HexCoreModel.box(glow, ps, 0.10f, 0.33f, 0.494f, 0.66f, 0.67f, 0.506f, 0x5530506A, full);
        HexCoreModel.box(glow, ps, 0.08f, 0.67f, 0.47f, 0.66f, 0.70f, 0.53f, 0x8890A8BE, full);
        HexCoreModel.box(glow, ps, 0.08f, 0.30f, 0.47f, 0.66f, 0.33f, 0.53f, 0x8890A8BE, full);
        // เนื้อหาบนจอเรืองแสง
        float pulse = 0.6f + 0.4f * (float) Math.sin(t * 0.15f);
        int a = (int) (200 * pulse);
        int cyan = (a << 24) | 0x4FC3F7;
        HexCoreModel.box(glow, ps, 0.14f, 0.60f, 0.490f, 0.36f, 0.62f, 0.510f, cyan, full);
        HexCoreModel.box(glow, ps, 0.14f, 0.55f, 0.490f, 0.30f, 0.56f, 0.510f, 0x994FC3F7, full);
        HexCoreModel.box(glow, ps, 0.48f, 0.38f, 0.490f, 0.53f, 0.46f, 0.510f, 0xCCFF8A3D, full);
        HexCoreModel.box(glow, ps, 0.54f, 0.38f, 0.490f, 0.59f, 0.46f, 0.510f, 0xCCFFE066, full);
        HexCoreModel.box(glow, ps, 0.48f, 0.47f, 0.490f, 0.59f, 0.52f, 0.510f, 0xCC4FA8F7, full);
        for (int i = 0; i < 5; i++) {
            float x = 0.14f + i * 0.06f;
            HexCoreModel.box(glow, ps, x, 0.37f, 0.491f, x + 0.003f, 0.50f, 0.509f, 0x444FC3F7, full);
        }
        HexCoreModel.box(glow, ps, 0.86f, 0.36f, 0.43f, 0.89f, 0.38f, 0.57f, (a << 24) | 0x4FC3F7, full);
        ps.popPose();
    }
}
