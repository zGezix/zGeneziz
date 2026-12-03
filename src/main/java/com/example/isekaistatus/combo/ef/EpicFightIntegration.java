package com.example.isekaistatus.combo.ef;

import com.example.isekaistatus.IsekaiStatusMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.forgeevent.SkillBuildEvent;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.passive.PassiveSkill;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** ส่วนที่ผูกกับ Epic Fight โดยตรง — ถูกโหลดเฉพาะตอนมี Epic Fight เท่านั้น */
public final class EpicFightIntegration {
    public static Skill COUNTER_BURST;

    public static void register(IEventBus modBus) {
        modBus.addListener(EpicFightIntegration::onSkillBuild);
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient())
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                    (yesman.epicfight.api.client.forgeevent.PrepareModelEvent ev) -> EfFirstPersonFix.onPrepare(ev));
    }

    private static void onSkillBuild(SkillBuildEvent event) {
        SkillBuildEvent.ModRegistryWorker worker = event.createRegistryWorker(IsekaiStatusMod.MOD_ID);
        COUNTER_BURST = worker.build("counter_burst", CounterBurstSkill::new, PassiveSkill.createPassiveBuilder());
        IsekaiStatusMod.LOGGER.info("[IsekaiStatus] Registered Epic Fight passive skill isekaistatus:counter_burst");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static boolean isEquipping(ServerPlayer player) {
        if (COUNTER_BURST == null) return false;
        PlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        return patch != null && patch.getSkillCapability() != null && patch.getSkillCapability().isEquipping(COUNTER_BURST);
    }

    private EpicFightIntegration() {}
}
