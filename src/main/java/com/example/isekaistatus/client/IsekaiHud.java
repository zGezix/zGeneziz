package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Set;

/**
 * HUD สถานะผู้เล่น (ธีมดำ-ฟ้า): ตราโลกในกรอบหกเหลี่ยม · ชื่อ + โลก · เลือด · สตามินา Epic Fight · สตามินา ParCool
 * ซ่อนหลอดเลือด/เกราะของ vanilla และหลอดสตามินาของ Epic Fight กับ ParCool (จะได้ไม่ซ้ำ)
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class IsekaiHud implements IGuiOverlay {
    public static final IsekaiHud INSTANCE = new IsekaiHud();
    private static final int S = 4; // texture px ต่อ 1 หน่วย GUI
    private static final ResourceLocation BASE = tex("hud_base"), OVER = tex("hud_overlay"),
            HP = tex("hud_hp"), STA = tex("hud_sta"), PK = tex("hud_pk");
    private static final ResourceLocation[] SIGIL = {tex("sigil_cyber"), tex("sigil_fantasy"), tex("sigil_demon"), tex("sigil_monster")};
    private static final ResourceLocation SIGIL_NONE = tex("sigil_none");
    private static final String[] TAG = {"CYBER", "ISEKAI", "GOD/DEMON", "MONSTER"};
    private static final int[] TAG_COL = {0xFF50DCFF, 0xFFBE96FF, 0xFFFFCD6E, 0xFFFF505A};
    /** โลกของผู้เล่น (CrystalType.ordinal, -1 = ไม่มี) ส่งมาจากเซิร์ฟ */
    private static volatile int world = -1;
    public static void setWorld(int w) { world = w; }
    private static final Set<ResourceLocation> HIDE = Set.of(
            VanillaGuiOverlay.PLAYER_HEALTH.id(), VanillaGuiOverlay.ARMOR_LEVEL.id(),
            new ResourceLocation("epicfight", "stamina_bar"), new ResourceLocation("parcool", "hud.stamina.host"));

    private static ResourceLocation tex(String n) { return new ResourceLocation(IsekaiStatusMod.MOD_ID, "textures/gui/hud/" + n + ".png"); }

    // ค่าที่ค่อยๆ ไหลตาม (ให้หลอดลื่น + แถบขาวตอนโดนตี)
    private float hpShown = -1, hpTrail = -1, staShown = -1, pkShown = -1;
    private long lastHitAt;

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.gameMode != null && mc.gameMode.canHurtPlayer() && !mc.options.hideGui;
    }

    /** ซ่อน HUD เดิมที่ซ้ำกับของเรา */
    @SubscribeEvent
    public static void onPre(RenderGuiOverlayEvent.Pre e) {
        if (active() && HIDE.contains(e.getOverlay().id())) e.setCanceled(true);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (!active() || mc.options.renderDebug) return;
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, mc.getDeltaFrameTime() / 20f * 1f);

        float max = Math.max(1f, p.getMaxHealth()), hp = Mth.clamp(p.getHealth() / max, 0, 1), abs = p.getAbsorptionAmount();
        if (hpShown < 0) { hpShown = hpTrail = hp; }
        if (hp < hpShown - 0.001f) lastHitAt = now;
        hpShown += (hp - hpShown) * Math.min(1f, dt * 14f);
        if (now - lastHitAt > 450) hpTrail += (hpShown - hpTrail) * Math.min(1f, dt * 5f);
        if (hpTrail < hpShown) hpTrail = hpShown;

        float[] ef = efStamina(p), pk = pkStamina(p);
        float sta = ef == null ? -1 : Mth.clamp(ef[0] / Math.max(0.01f, ef[1]), 0, 1);
        float pkv = pk == null ? -1 : Mth.clamp(pk[0] / Math.max(1f, pk[1]), 0, 1);
        if (sta >= 0) { if (staShown < 0) staShown = sta; staShown += (sta - staShown) * Math.min(1f, dt * 12f); }
        if (pkv >= 0) { if (pkShown < 0) pkShown = pkv; pkShown += (pkv - pkShown) * Math.min(1f, dt * 12f); }

        int x0 = 4, y0 = 4;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.pose().pushPose();
        g.pose().translate(x0, y0, 0);

        // ----- ชั้น texture (หน่วย = px ของ texture, 4 px ต่อ 1 หน่วย GUI) -----
        g.pose().pushPose();
        g.pose().scale(1f / S, 1f / S, 1f);
        g.blit(BASE, 0, 0, 0, 0, 672, 176, 672, 176);
        int hx = 166, hy = 58, hw = 468, hh = 20;
        if (hpTrail > hpShown + 0.002f) {
            g.setColor(1f, 0.95f, 0.88f, 0.85f);
            g.blit(HP, hx, hy, (int) (hw * hpTrail), hh, 0, 0, (int) (hw * hpTrail), hh, hw, hh);
            g.setColor(1f, 1f, 1f, 1f);
        }
        float low = hp < 0.3f ? 0.7f + 0.3f * Mth.sin(now / 140f) : 1f;
        g.setColor(low, low, low, 1f);
        if (hpShown > 0.001f) g.blit(HP, hx, hy, (int) (hw * hpShown), hh, 0, 0, (int) (hw * hpShown), hh, hw, hh);
        g.setColor(1f, 1f, 1f, 1f);
        if (staShown > 0.001f) g.blit(STA, 164, 102, (int) (384 * staShown), 8, 0, 0, (int) (384 * staShown), 8, 384, 8);
        if (pkShown > 0.001f) g.blit(PK, 163, 127, (int) (305 * pkShown), 5, 0, 0, (int) (305 * pkShown), 5, 305, 5);
        g.blit(OVER, 0, 0, 0, 0, 672, 176, 672, 176);
        int w = world;
        float pulse = 0.85f + 0.15f * Mth.sin(now / 600f);
        g.setColor(pulse, pulse, pulse, 1f);
        g.blit(w >= 0 && w < SIGIL.length ? SIGIL[w] : SIGIL_NONE, 32, 44, 0, 0, 88, 88, 88, 88);
        g.setColor(1f, 1f, 1f, 1f);
        g.pose().popPose();

        // ----- ข้อความ -----
        Font f = mc.font;
        String name = p.getGameProfile().getName();
        g.drawString(f, name, 41, 3, 0xFFECF8FF, true);
        if (w >= 0 && w < TAG.length) {
            g.pose().pushPose();
            g.pose().translate(41 + f.width(name) + 5, 4.4f, 0);
            g.pose().scale(0.75f, 0.75f, 1f);
            g.drawString(f, TAG[w], 0, 0, TAG_COL[w], true);
            g.pose().popPose();
        }
        String hpTxt = Mth.ceil(p.getHealth()) + " / " + Mth.ceil(max);
        if (abs > 0) hpTxt = "+" + Mth.ceil(abs) + "  " + hpTxt;
        g.pose().pushPose();
        g.pose().translate(160 - f.width(hpTxt) * 0.8f, 4.4f, 0);
        g.pose().scale(0.8f, 0.8f, 1f);
        g.drawString(f, hpTxt, 0, 0, hp < 0.3f ? 0xFFFF8A94 : 0xFFFFFFFF, true);
        g.pose().popPose();
        int armor = p.getArmorValue();
        if (armor > 0) {
            String a = "◈ " + armor;
            g.pose().pushPose();
            g.pose().translate(144, 23.6f, 0);
            g.pose().scale(0.75f, 0.75f, 1f);
            g.drawString(f, a, 0, 0, 0xFFB8ECFF, true);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    // ---------------- สตามินาจากม็อดอื่น (reflection) ----------------
    private static Method efGet, efSta, efMax;
    private static boolean efTried;

    private static float[] efStamina(LocalPlayer p) {
        if (!efTried) {
            efTried = true;
            if (ModList.get().isLoaded("epicfight")) try {
                Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                Class<?> pp = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
                efGet = caps.getMethod("getPlayerPatch", net.minecraft.world.entity.player.Player.class);
                efSta = pp.getMethod("getStamina"); efMax = pp.getMethod("getMaxStamina");
            } catch (Throwable t) { efGet = null; }
        }
        if (efGet == null) return null;
        try {
            Object patch = efGet.invoke(null, p);
            if (patch == null) return null;
            return new float[]{(Float) efSta.invoke(patch), (Float) efMax.invoke(patch)};
        } catch (Throwable t) { return null; }
    }

    private static Method pkGet, pkVal, pkMax;
    private static Class<?> pkEf;
    private static boolean pkTried;

    private static float[] pkStamina(LocalPlayer p) {
        if (!pkTried) {
            pkTried = true;
            if (ModList.get().isLoaded("parcool")) try {
                Class<?> is = Class.forName("com.alrex.parcool.common.capability.IStamina");
                pkGet = is.getMethod("get", net.minecraft.world.entity.player.Player.class);
                pkVal = is.getMethod("get"); pkMax = is.getMethod("getActualMaxStamina");
                try { pkEf = Class.forName("com.alrex.parcool.extern.epicfight.EpicFightStamina"); } catch (Throwable ignored) {}
            } catch (Throwable t) { pkGet = null; }
        }
        if (pkGet == null) return null;
        try {
            Object st = pkGet.invoke(null, p);
            if (st == null || (pkEf != null && pkEf.isInstance(st))) return null; // ParCool ใช้สตามินาเดียวกับ Epic Fight อยู่แล้ว
            return new float[]{((Number) pkVal.invoke(st)).floatValue(), ((Number) pkMax.invoke(st)).floatValue()};
        } catch (Throwable t) { return null; }
    }

    private IsekaiHud() {}
}
