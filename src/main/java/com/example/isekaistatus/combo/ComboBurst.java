package com.example.isekaistatus.combo;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.arena.ArenaData;
import com.example.isekaistatus.config.GrokConfig;
import com.example.isekaistatus.network.BurstChargesS2CPacket;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Counter Burst (passive)
 *  โดนตีติดกันหลายครั้ง (คอมโบ) → ได้ชาร์จ "ระเบิดคลื่นพลัง" เก็บไว้ใช้ทีหลังได้ (ไม่หายตอนออกเกม)
 *  กดปุ่ม (ค่าเริ่มต้น B) → คลื่นพลังผลักทุกคนรอบตัวกระเด็น แล้วล้มนอนด้วยท่าของ Epic Fight
 *  เอฟเฟกต์: Effekseer "isekaistatus:combo_burst" ผ่าน AAA Particles
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class ComboBurst {
    private static final String TAG = "isekaistatus_burst_charges";

    private record Combo(int count, long last) {}
    private record Pending(LivingEntity target, int delay) {}

    private static final Map<UUID, Combo> COMBOS = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    private static final List<Pending> KNOCKDOWNS = new ArrayList<>();
    private static final Map<UUID, Long> IFRAME = new HashMap<>();

    /** i-frame: คนที่เพิ่งกดระเบิดไม่โดนดาเมจชั่วครู่ */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        Long until = IFRAME.get(event.getEntity().getUUID());
        if (until == null) return;
        if (System.currentTimeMillis() < until) event.setCanceled(true);
        else IFRAME.remove(event.getEntity().getUUID());
    }

    public static int charges(ServerPlayer p) {
        return p.getPersistentData().getInt(TAG);
    }

    private static void setCharges(ServerPlayer p, int n, boolean gained) {
        p.getPersistentData().putInt(TAG, n);
        ModMessages.sendToPlayer(new BurstChargesS2CPacket(n, gained), p);
    }

    // ---------- นับคอมโบที่โดน ----------
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        if (event.isCanceled() || !GrokConfig.BURST_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim) return;
        if (!EpicFightCompat.hasPassive(victim)) return;
        if (GrokConfig.BURST_ONLY_ARENA.get()
                && ArenaData.get(victim.server).find(victim.level().dimension(), victim.position()) == null) return;

        long now = System.currentTimeMillis();
        long window = (long) (GrokConfig.BURST_WINDOW.get() * 1000);
        Combo c = COMBOS.get(victim.getUUID());
        int count = (c == null || now - c.last() > window) ? 1 : c.count() + 1;

        if (count >= GrokConfig.BURST_HITS.get()) {
            COMBOS.remove(victim.getUUID());
            int cur = charges(victim);
            if (cur < GrokConfig.BURST_MAX_CHARGES.get()) {
                setCharges(victim, cur + 1, true);
                victim.level().playSound(null, victim.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.8f);
            }
        } else {
            COMBOS.put(victim.getUUID(), new Combo(count, now));
        }
    }

    // ---------- กดใช้ ----------
    public static void activate(ServerPlayer p) {
        if (!GrokConfig.BURST_ENABLED.get() || !p.isAlive() || p.isSpectator()) return;
        int cur = charges(p);
        if (cur <= 0 || !EpicFightCompat.hasPassive(p)) return;
        long now = System.currentTimeMillis();
        Long cd = COOLDOWN.get(p.getUUID());
        if (cd != null && now - cd < 800) return;
        COOLDOWN.put(p.getUUID(), now);
        setCharges(p, cur - 1, false);
        IFRAME.put(p.getUUID(), now + (long) (GrokConfig.BURST_IFRAME.get() * 1000));

        ServerLevel level = p.serverLevel();
        Vec3 c = p.position();
        double r = GrokConfig.BURST_RADIUS.get(), kb = GrokConfig.BURST_KNOCKBACK.get();
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> e != p && e.isAlive() && !(e instanceof Player pl && (pl.isSpectator() || pl.isCreative()))
                        && e.distanceToSqr(p) <= r * r);
        for (LivingEntity t : targets) {
            Vec3 d = new Vec3(t.getX() - c.x, 0, t.getZ() - c.z);
            if (d.lengthSqr() < 1e-4) d = Vec3.directionFromRotation(0, p.getYRot());
            d = d.normalize();
            double falloff = 1.0 - 0.4 * (Math.sqrt(t.distanceToSqr(p)) / r);
            t.setDeltaMovement(d.x * kb * falloff, 0.45 + 0.2 * falloff, d.z * kb * falloff);
            t.hurtMarked = true;
            t.hasImpulse = true;
            if (GrokConfig.BURST_KNOCKDOWN.get()) KNOCKDOWNS.add(new Pending(t, 4));
        }

        playEffect(level, c);
        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5f, 1.6f);
        level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3, SoundSource.PLAYERS, 0.6f, 1.2f);
    }

    private static void playEffect(ServerLevel level, Vec3 c) {
        MinecraftServer server = level.getServer();
        if (server.getCommands().getDispatcher().getRoot().getChild("spawnaaaparticle") != null) {
            var src = server.createCommandSourceStack().withLevel(level).withPosition(c).withRotation(Vec2.ZERO)
                    .withPermission(4).withSuppressedOutput();
            float scale = (float) (GrokConfig.BURST_RADIUS.get() / 5.0);
            server.getCommands().performPrefixedCommand(src, "spawnaaaparticle \"isekaistatus:combo_burst\" "
                    + String.format(java.util.Locale.ROOT, "%.2f", scale));
        } else {
            level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 1, c.z, 2, 0.3, 0.3, 0.3, 0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1, c.z, 80, 1.5, 0.5, 1.5, 0.6);
            level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
        }
    }

    // ---------- ล้มนอนหลังกระเด็นไปแล้วนิดนึง ----------
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || KNOCKDOWNS.isEmpty()) return;
        List<Pending> next = new ArrayList<>();
        for (Iterator<Pending> it = KNOCKDOWNS.iterator(); it.hasNext(); ) {
            Pending pd = it.next();
            if (pd.delay() > 0) {
                next.add(new Pending(pd.target(), pd.delay() - 1));
            } else if (pd.target().isAlive()) {
                EpicFightCompat.knockdown(pd.target());
            }
        }
        KNOCKDOWNS.clear();
        KNOCKDOWNS.addAll(next);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) ModMessages.sendToPlayer(new BurstChargesS2CPacket(charges(p), false), p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.Clone event) {
        // เก็บชาร์จไว้แม้ตาย
        if (event.getEntity() instanceof ServerPlayer np) {
            int n = event.getOriginal().getPersistentData().getInt(TAG);
            np.getPersistentData().putInt(TAG, n);
        }
    }

    @SubscribeEvent
    public static void onRespawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) ModMessages.sendToPlayer(new BurstChargesS2CPacket(charges(p), false), p);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        COMBOS.remove(event.getEntity().getUUID());
        COOLDOWN.remove(event.getEntity().getUUID());
    }

    private ComboBurst() {}
}
