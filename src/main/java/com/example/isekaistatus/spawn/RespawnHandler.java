package com.example.isekaistatus.spawn;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.config.IsekaiConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * ระบบตาย/เกิดใหม่:
 * ตาย → ไม่มีหน้าจอตาย กลายเป็น spectator 5 วิ → เกิดที่คริสตัลของทีมตัวเอง
 * ถ้าทีมของผู้เล่นไม่มีคริสตัล (หรือไม่มีทีม) จะใช้ระบบตายปกติของ Minecraft
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class RespawnHandler {
    private static final String TAG_PENDING = "isekaistatus_pending_respawn";
    private static final String TAG_ATTR_RESET = "isekaistatus_attr_reset_v2";

    private record Pending(int ticksLeft, GameType previousMode) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    /** ผู้เล่นคนนี้จะไปเกิดที่คริสตัลของทีมไหม (ใช้ตัดสินว่าข้ามสถานะล้มของ Hardcore Revival) */
    public static boolean hasCrystalRespawn(ServerPlayer player) {
        if (!IsekaiConfig.RESPAWN_ENABLED.get() || player.isSpectator() || player.level().getLevelData().isHardcore()) return false;
        PlayerTeam team = player.getScoreboard().getPlayersTeam(player.getScoreboardName());
        return team != null && SpawnCrystalData.get(player.server).findForTeam(team.getName(), player.level().dimension(), player.blockPosition()) != null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (!IsekaiConfig.RESPAWN_ENABLED.get() || player.isSpectator()) return;
        if (player.level().getLevelData().isHardcore()) return;

        PlayerTeam team = player.getScoreboard().getPlayersTeam(player.getScoreboardName());
        if (team == null) return;
        SpawnCrystalData.Entry crystal = SpawnCrystalData.get(player.server)
                .findForTeam(team.getName(), player.level().dimension(), player.blockPosition());
        if (crystal == null) return;

        event.setCanceled(true);
        String cause = player.getCombatTracker().getDeathMessage().getString();
        simulateDeath(player, event.getSource());

        GameType prev = player.gameMode.getGameModeForPlayer();
        if (prev == GameType.SPECTATOR) prev = GameType.SURVIVAL;
        int ticks = IsekaiConfig.SPECTATOR_SECONDS.get() * 20;
        PENDING.put(player.getUUID(), new Pending(ticks, prev));

        CompoundTag tag = new CompoundTag();
        tag.putString("mode", prev.getName());
        player.getPersistentData().put(TAG_PENDING, tag);

        player.setGameMode(GameType.SPECTATOR);
        com.example.isekaistatus.network.ModMessages.sendToPlayer(
                new com.example.isekaistatus.network.DeathFxS2CPacket(crystal.type.ordinal(), ticks, cause), player);
    }

    /** ทำสิ่งที่การตายปกติทำ (ข้อความตาย, ดรอปของ, XP, สถิติ) แต่ไม่ให้ขึ้นหน้าจอตาย */
    private static void simulateDeath(ServerPlayer player, DamageSource source) {
        ServerLevel level = player.serverLevel();
        GameRules rules = level.getGameRules();

        if (rules.getBoolean(GameRules.RULE_SHOWDEATHMESSAGES)) {
            player.server.getPlayerList().broadcastSystemMessage(player.getCombatTracker().getDeathMessage(), false);
        }
        if (!rules.getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && EnchantmentHelper.hasVanishingCurse(s)) inv.removeItemNoUpdate(i);
            }
            inv.dropAll();
            int xp = Math.min(player.experienceLevel * 7, 100);
            if (xp > 0) ExperienceOrb.award(level, player.position(), xp);
            player.setExperienceLevels(0);
            player.setExperiencePoints(0);
        }

        player.awardStat(Stats.DEATHS);
        player.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH));
        player.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        player.setLastDeathLocation(Optional.of(GlobalPos.of(level.dimension(), player.blockPosition())));

        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5.0f);
        player.clearFire();
        player.setTicksFrozen(0);
        player.setAirSupply(player.getMaxAirSupply());
        player.fallDistance = 0;
        player.setDeltaMovement(Vec3.ZERO);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Pending p = PENDING.get(player.getUUID());
        if (p == null) return;

        int left = p.ticksLeft() - 1;
        if (left <= 0) {
            finishRespawn(player, p.previousMode());
            return;
        }
        PENDING.put(player.getUUID(), new Pending(left, p.previousMode()));

    }

    private static void finishRespawn(ServerPlayer player, GameType mode) {
        PENDING.remove(player.getUUID());
        player.getPersistentData().remove(TAG_PENDING);

        SpawnCrystalData.Entry crystal = null;
        PlayerTeam team = player.getScoreboard().getPlayersTeam(player.getScoreboardName());
        if (team != null) {
            crystal = SpawnCrystalData.get(player.server).findForTeam(team.getName(), player.level().dimension(), player.blockPosition());
        }

        ServerLevel target = crystal != null ? player.server.getLevel(crystal.dimension) : null;
        if (crystal != null && target != null) {
            Vec3 spot = findSafeSpot(target, crystal.pos);
            double dx = crystal.pos.getX() + 0.5 - spot.x, dz = crystal.pos.getZ() + 0.5 - spot.z;
            float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
            player.teleportTo(target, spot.x, spot.y, spot.z, yaw, 0.0f);
            target.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 1, spot.z, 40, 0.4, 0.8, 0.4, 0.05);
            target.playSound(null, BlockPos.containing(spot), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 1.0f, 1.2f);
        } else {
            // คริสตัลถูกทุบไประหว่างรอ → ไปจุดเกิดของโลกหลัก
            ServerLevel overworld = player.server.overworld();
            BlockPos sp = overworld.getSharedSpawnPos();
            player.teleportTo(overworld, sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, 0, 0);
        }
        player.setGameMode(mode);
        player.setHealth(player.getMaxHealth());
        player.fallDistance = 0;
        player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
    }

    /** หาพื้นที่ว่างรอบคริสตัล (รัศมี 2-5 บล็อก) ให้ยืนได้ไม่ติดบล็อก */
    private static Vec3 findSafeSpot(ServerLevel level, BlockPos center) {
        int[] dys = {0, 1, -1, 2, -2, 3};
        for (int r = 2; r <= 5; r++) {
            for (int step = 0; step < 12; step++) {
                double a = step * (Math.PI * 2 / 12);
                for (int dy : dys) {
                    BlockPos p = center.offset((int) Math.round(Math.cos(a) * r), dy, (int) Math.round(Math.sin(a) * r));
                    if (isStandable(level, p)) return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                }
            }
        }
        return new Vec3(center.getX() + 2.5, center.getY() + 1, center.getZ() + 0.5);
    }

    private static boolean isStandable(ServerLevel level, BlockPos p) {
        BlockState feet = level.getBlockState(p), head = level.getBlockState(p.above()), below = level.getBlockState(p.below());
        return feet.getCollisionShape(level, p).isEmpty() && feet.getFluidState().isEmpty()
                && head.getCollisionShape(level, p.above()).isEmpty() && head.getFluidState().isEmpty()
                && !below.getCollisionShape(level, p.below()).isEmpty()
                && !(below.getBlock() instanceof SpawnCrystalBlock) && !(below.getBlock() instanceof SpawnCrystalPartBlock);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag data = player.getPersistentData();

        // เวอร์ชันเก่าของ mod เคยเพิ่ม STR/VIT/AGI ไปที่ค่าพื้นฐาน → รีเซ็ตกลับค่าปกติครั้งเดียว
        if (!data.getBoolean(TAG_ATTR_RESET)) {
            resetBase(player.getAttribute(Attributes.ATTACK_DAMAGE), 1.0);
            resetBase(player.getAttribute(Attributes.MAX_HEALTH), 20.0);
            resetBase(player.getAttribute(Attributes.MOVEMENT_SPEED), 0.1);
            if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
            data.putBoolean(TAG_ATTR_RESET, true);
        }

        // ออกจากเกมตอนกำลังรอเกิด → เกิดทันทีที่เข้ามาใหม่
        if (data.contains(TAG_PENDING)) {
            GameType mode = GameType.byName(data.getCompound(TAG_PENDING).getString("mode"), GameType.SURVIVAL);
            PENDING.put(player.getUUID(), new Pending(20, mode));
        }
    }

    private static void resetBase(AttributeInstance attr, double value) {
        if (attr != null) attr.setBaseValue(value);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID()); // tag ยังอยู่ใน persistent data
    }

    private RespawnHandler() {}
}
