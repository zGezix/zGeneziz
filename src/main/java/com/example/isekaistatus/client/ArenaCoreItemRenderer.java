package com.example.isekaistatus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** วาด Arena Core ในมือ / ในช่องเก็บของ / ตอนถูกโยน เป็นโมเดล 3 มิติ */
public class ArenaCoreItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static ArenaCoreItemRenderer instance;

    public static ArenaCoreItemRenderer get() {
        if (instance == null) instance = new ArenaCoreItemRenderer();
        return instance;
    }

    private ArenaCoreItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        float t = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0)
                + Minecraft.getInstance().getFrameTime();
        ps.pushPose();
        boolean hand = ctx.firstPerson() || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        ps.translate(0.5, hand ? 0.25 + 0.03 * Math.sin(t * 0.1) : 0.22, 0.5);
        float s = ctx == ItemDisplayContext.GUI ? 0.72f : 0.9f;
        ps.scale(s, s, s);
        float glow = 0.8f + 0.2f * (float) Math.sin(t * 0.15f);
        // ตอนถือ: วงนอกกางนิดๆ ดูเหมือนอุปกรณ์กำลังทำงาน
        HexCoreModel.render(ps, buf, light, t, 1.6f, hand ? 0.35f : 0f, glow);
        ps.popPose();
    }
}
