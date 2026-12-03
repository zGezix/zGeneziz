package com.example.isekaistatus;

import com.example.isekaistatus.config.ClientSettings;
import com.example.isekaistatus.config.IsekaiConfig;
import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.spawn.ModBlocks;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(IsekaiStatusMod.MOD_ID)
public class IsekaiStatusMod {
    public static final String MOD_ID = "isekaistatus";
    public static final Logger LOGGER = LogUtils.getLogger();

    public IsekaiStatusMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.register(modEventBus);
        com.example.isekaistatus.core.ModEntities.register(modEventBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, IsekaiConfig.SPEC, "isekaistatus-common.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientSettings.SPEC, "isekaistatus-client.toml");

        modEventBus.addListener(this::commonSetup);
        if (ModList.get().isLoaded("epicfight")) {
            try {
                com.example.isekaistatus.combo.ef.EpicFightIntegration.register(modEventBus);
            } catch (Throwable t) {
                LOGGER.error("[IsekaiStatus] Could not register Epic Fight skill (version mismatch?)", t);
            }
        }
        modEventBus.addListener(this::sendImc);
        if (ModList.get().isLoaded("hardcorerevival"))
            modEventBus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent e) ->
                    com.example.isekaistatus.spawn.HardcoreRevivalCompat.register());

        // โหลด addon ของ Plasmo Voice เฉพาะตอนที่ติดตั้ง Plasmo Voice ไว้
        // (แยกคลาสไว้ เพื่อไม่ให้ Java โหลดคลาสของ Plasmo Voice ถ้าไม่มี mod นั้น)
        if (ModList.get().isLoaded("plasmovoice")) {
            try {
                com.example.isekaistatus.voice.VoiceAddonLoader.load();
                LOGGER.info("[IsekaiStatus] Plasmo Voice found - Datapad phone calls enabled");
            } catch (Throwable t) {
                LOGGER.error("[IsekaiStatus] Failed to load Plasmo Voice addon (check Plasmo Voice version)", t);
            }
        } else {
            LOGGER.info("[IsekaiStatus] Plasmo Voice not installed - Datapad calls have no voice");
        }
    }

    /** บอก Carry On ว่าห้ามอุ้มคริสตัลจุดเกิด (มี tag forge:immovable สำรองอีกชั้น) */
    private void sendImc(final net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent event) {
        if (!ModList.get().isLoaded("carryon")) return;
        for (String id : new String[]{"crystal_cyber", "crystal_fantasy", "crystal_demon", "crystal_monster", "crystal_part"}) {
            String full = MOD_ID + ":" + id;
            net.minecraftforge.fml.InterModComms.sendTo("carryon", "blacklistBlock", () -> full);
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModMessages::register);
    }
}
