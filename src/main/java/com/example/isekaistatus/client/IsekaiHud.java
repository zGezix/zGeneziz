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
 * HUD สถานะผู้เล่น (ธีมดำ-ฟ้า): รูปหน้าในกรอบเพชร · ชื่อ · เลือด · สตามินา Epic Fight · สตามินา ParCool · เลเวล
 * ซ่อนหลอดเลือด/เกราะ/XP ของ vanilla และหลอดสตามินาของ Epic Fight กับ ParCool (จะได้ไม่ซ้ำ)
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class IsekaiHud implements IGuiOverlay {
    public static final IsekaiHud INSTANCE = new IsekaiHud();
    private static final int S = 4; // texture px ต่อ 1 หน่วย GUI
    private static final ResourceLocation BARS = tex("hud_bars"), PORTRAIT = tex("hud_portrait"), PBG = tex("hud_portrait_bg"),
            HP = tex("hud_hp"), STA = tex("hud_sta"), PK = tex("hud_pk");
    private static final Set<ResourceLocation> HIDE = Set.of(
            VanillaGuiOverlay.PLAYER_HEALTH.id(), VanillaGuiOverlay.ARMOR_LEVEL.id(), VanillaGuiOverlay.EXPERIENCE_BAR.id(),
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

        int x0 = 6, y0 = 6;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.pose().pushPose();
        g.pose().translate(x0, y0, 0);

        // ----- ชั้น texture (หน่วย = px ของ texture) -----
        g.pose().pushPose();
        g.pose().scale(1f / S, 1f / S, 1f);
        g.blit(BARS, 0, 0, 0, 0, 688, 240, 688, 240);
        // HP: แถบขาวที่หายไป แล้วตามด้วยแถบเลือด
        int hx = Math.round(38.2f * S), hy = Math.round(17.2f * S), hw = Math.round(128.5f * S), hh = Math.round(9.6f * S);
        if (hpTrail > hpShown + 0.002f) {
            g.setColor(1f, 0.95f, 0.85f, 0.9f);
            g.blit(HP, hx, hy, (int) (hw * hpTrail), hh, 0, 0, (int) (512 * hpTrail), 40, 512, 40);
            g.setColor(1f, 1f, 1f, 1f);
        }
        float low = hp < 0.3f ? 0.75f + 0.25f * Mth.sin(now / 140f) : 1f;
        g.setColor(low, low, low, 1f);
        if (hpShown > 0.001f) g.blit(HP, hx, hy, (int) (hw * hpShown), hh, 0, 0, (int) (512 * hpShown), 40, 512, 40);
        g.setColor(1f, 1f, 1f, 1f);
        if (staShown >= 0 && staShown > 0.001f)
            g.blit(STA, Math.round(37.8f * S), Math.round(32.8f * S), (int) (103f * S * staShown), Math.round(4.4f * S), 0, 0, (int) (416 * staShown), 16, 416, 16);
        if (pkShown >= 0 && pkShown > 0.001f)
            g.blit(PK, Math.round(37.5f * S), Math.round(42.5f * S), (int) (83.6f * S * pkShown), 12, 0, 0, (int) (336 * pkShown), 12, 336, 12);
        // XP
        g.fill(60 * S, 52 * S, (int) ((60 + 82 * p.experienceProgress) * S), 54 * S, 0xFF4FC8FF);
        // รูปหน้า
        g.blit(PBG, Math.round((26 - 18.6f) * S), Math.round((29 - 18.6f) * S), 0, 0, 148, 148, 148, 148);
        ResourceLocation face = Face.get(p);
        if (face != null) g.blit(face, (26 - 15) * S, (29 - 15) * S, 0, 0, 30 * S, 30 * S, 30 * S, 30 * S);
        g.blit(PORTRAIT, 0, 0, 0, 0, 688, 240, 688, 240);
        g.pose().popPose();

        // ----- ข้อความ -----
        Font f = mc.font;
        String name = p.getGameProfile().getName();
        g.drawString(f, name, 52, 4, 0xFFEAF8FF, true);
        int nw = f.width(name);
        g.fill(52, 13, 52 + Math.min(nw + 18, 110), 14, 0x664FC8FF);
        String hpTxt = Mth.ceil(p.getHealth()) + " / " + Mth.ceil(max);
        int tw = f.width(hpTxt);
        int tx = 38 + (128 - tw) / 2;
        g.drawString(f, hpTxt, tx, 18, 0xFFFFFFFF, true);
        if (abs > 0) g.drawString(f, "+" + Mth.ceil(abs), tx + tw + 4, 18, 0xFFFFD86B, true);
        int armor = p.getArmorValue();
        if (armor > 0) {
            String a = "◈ " + armor;
            g.drawString(f, a, 144 - f.width(a), 31, 0xFFB8ECFF, true);
        }
        String lv = String.valueOf(p.experienceLevel);
        g.pose().pushPose();
        g.pose().translate(47 - f.width(lv) * 0.45f, 49.2f, 0);
        g.pose().scale(0.9f, 0.9f, 1f);
        g.drawString(f, lv, 0, 0, 0xFFB8ECFF, true);
        g.pose().popPose();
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

    // ---------------- รูปหน้าจากสกิน (ตัดเป็นเพชร) ----------------
    static final class Face {
        private static ResourceLocation skinRl, faceRl;
        private static DynamicTexture faceTex;
        private static long retryAt;

        static ResourceLocation get(LocalPlayer p) {
            ResourceLocation skin = p.getSkinTextureLocation();
            if (skin.equals(skinRl) && faceRl != null) return faceRl;
            long now = System.currentTimeMillis();
            if (now < retryAt) return faceRl;
            retryAt = now + 2000;
            NativeImage src = read(skin);
            if (src == null) return faceRl;
            try (src) {
                int k = Math.max(1, src.getWidth() / 64), N = 30 * S; // 120x120
                NativeImage out = new NativeImage(N, N, true);
                float half = N / 2f, rad = 17.4f * S;
                for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
                    if (Math.abs(x + 0.5f - half) + Math.abs(y + 0.5f - half) > rad) { out.setPixelRGBA(x, y, 0); continue; }
                    int fx = (int) (x * 8f * k / N), fy = (int) (y * 8f * k / N);
                    int base = src.getPixelRGBA(8 * k + fx, 8 * k + fy) | 0xFF000000;
                    int hat = src.getPixelRGBA(40 * k + fx, 8 * k + fy);
                    out.setPixelRGBA(x, y, ((hat >>> 24) & 0xFF) > 16 ? hat | 0xFF000000 : base);
                }
                if (faceTex != null) faceTex.close();
                faceTex = new DynamicTexture(out);
                faceRl = Minecraft.getInstance().getTextureManager().register("isekai_hud_face", faceTex);
                skinRl = skin;
            } catch (Throwable t) { IsekaiStatusMod.LOGGER.debug("[HUD] face failed {}", t.toString()); }
            return faceRl;
        }

        private static NativeImage read(ResourceLocation rl) {
            try {
                var tex = Minecraft.getInstance().getTextureManager().getTexture(rl);
                RenderSystem.bindTexture(tex.getId());
                int w = GlStateManager._getTexLevelParameter(3553, 0, 4096), h = GlStateManager._getTexLevelParameter(3553, 0, 4097);
                if (w < 64 || h < 64 || w > 1024) return null;
                NativeImage img = new NativeImage(w, h, false);
                img.downloadTexture(0, false);
                return img;
            } catch (Throwable t) { return null; }
        }
    }

    private IsekaiHud() {}
}
