package com.example.isekaistatus.combo;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.arena.ArenaData;
import com.example.isekaistatus.config.IsekaiConfig;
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

    private static final String IFRAME_TAG = "isekaistatus_iframe";

    /** อยู่ในช่วง i-frame ไหม */
    public static boolean inIframe(net.minecraft.world.entity.Entity e) {
        Long until = IFRAME.get(e.getUUID());
        return until != null && System.currentTimeMillis() < until;
    }

    private static void startIframe(ServerPlayer p) {
        IFRAME.put(p.getUUID(), System.currentTimeMillis() + (long) (IsekaiConfig.BURST_IFRAME.get() * 1000));
        if (!p.isInvulnerable()) {
            p.setInvulnerable(true);              // vanilla: hurt() คืน false ก่อนทุกอย่าง (ไม่ดาเมจ/ไม่ฮิต/ไม่น็อคแบ็ค)
            p.getPersistentData().putBoolean(IFRAME_TAG, true);
        }
        p.invulnerableTime = Math.max(p.invulnerableTime, 20);
    }

    private static void endIframe(ServerPlayer p) {
        IFRAME.remove(p.getUUID());
        if (p.getPersistentData().getBoolean(IFRAME_TAG)) {
            p.getPersistentData().remove(IFRAME_TAG);
            p.setInvulnerable(false);
        }
    }

    private static void dodged(net.minecraft.world.entity.LivingEntity e) {
        if (e.level() instanceof ServerLevel sl && e.tickCount % 3 == 0) {
            sl.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1, e.getZ(), 6, 0.3, 0.5, 0.3, 0.05);
            sl.playSound(null, e.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.15f, 2.0f);
        }
    }

    /** i-frame: ไม่โดนดาเมจ ไม่โดนฮิต ไม่น็อคแบ็ค (กันทุกชั้น เผื่อ Epic Fight ส่งดาเมจทางอื่น) */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (inIframe(event.getEntity())) { event.setCanceled(true); dodged(event.getEntity()); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onHurtIframe(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (inIframe(event.getEntity())) { event.setAmount(0); event.setCanceled(true); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDamageIframe(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
        if (inIframe(event.getEntity())) { event.setAmount(0); event.setCanceled(true); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onKnockIframe(net.minecraftforge.event.entity.living.LivingKnockBackEvent event) {
        if (inIframe(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTickIframe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (p.getPersistentData().getBoolean(IFRAME_TAG) && !inIframe(p)) endIframe(p);
        else if (inIframe(p)) p.invulnerableTime = Math.max(p.invulnerableTime, 10);
    }

    @SubscribeEvent
    public static void onLoginIframe(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.getPersistentData().getBoolean(IFRAME_TAG)) endIframe(p);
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
        if (event.isCanceled() || !IsekaiConfig.BURST_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim) return;
        if (!EpicFightCompat.hasPassive(victim)) return;
        if (IsekaiConfig.BURST_ONLY_ARENA.get()
                && ArenaData.get(victim.server).find(victim.level().dimension(), victim.position()) == null) return;

        long now = System.currentTimeMillis();
        long window = (long) (IsekaiConfig.BURST_WINDOW.get() * 1000);
        Combo c = COMBOS.get(victim.getUUID());
        int count = (c == null || now - c.last() > window) ? 1 : c.count() + 1;

        if (count >= IsekaiConfig.BURST_HITS.get()) {
            COMBOS.remove(victim.getUUID());
            int cur = charges(victim);
            if (cur < IsekaiConfig.BURST_MAX_CHARGES.get()) {
                setCharges(victim, cur + 1, true);
                victim.level().playSound(null, victim.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.8f);
            }
        } else {
            COMBOS.put(victim.getUUID(), new Combo(count, now));
        }
    }

    // ---------- กดใช้ ----------
    public static void activate(ServerPlayer p) {
        if (!IsekaiConfig.BURST_ENABLED.get() || !p.isAlive() || p.isSpectator()) return;
        int cur = charges(p);
        if (cur <= 0 || !EpicFightCompat.hasPassive(p)) return;
        long now = System.currentTimeMillis();
        Long cd = COOLDOWN.get(p.getUUID());
        if (cd != null && now - cd < 800) return;
        COOLDOWN.put(p.getUUID(), now);
        setCharges(p, cur - 1, false);
        startIframe(p);

        ServerLevel level = p.serverLevel();
        Vec3 c = p.position();
        double r = IsekaiConfig.BURST_RADIUS.get(), kb = IsekaiConfig.BURST_KNOCKBACK.get();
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
            if (IsekaiConfig.BURST_KNOCKDOWN.get()) KNOCKDOWNS.add(new Pending(t, 4));
        }

        playEffect(level, c);
    }

    private static void playEffect(ServerLevel level, Vec3 c) {
        float r = (float) (double) IsekaiConfig.BURST_RADIUS.get();
        com.example.isekaistatus.core.BurstShatterEntity.spawn(level, c, r);
        // ฝุ่นที่ถูกคลื่นกระแทกปัดออก
        for (int i = 0; i < 36; i++) {
            double th = i * Math.PI * 2 / 36;
            double dx = Math.cos(th), dz = Math.sin(th);
            level.sendParticles(ParticleTypes.CLOUD, c.x + dx * r * 0.35, c.y + 0.2, c.z + dz * r * 0.35, 0, dx, 0.05, dz, 0.55);
            level.sendParticles(ParticleTypes.POOF, c.x + dx * r * 0.7, c.y + 0.15, c.z + dz * r * 0.7, 0, dx, 0.02, dz, 0.35);
        }
        level.sendParticles(ParticleTypes.FLASH, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1, c.z, 40, r * 0.3, 0.6, r * 0.3, 0.5);
        level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.WARDEN_SONIC_BOOM, net.minecraft.sounds.SoundSource.PLAYERS, 0.55f, 1.35f);
        level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.PLAYERS, 0.45f, 1.5f);
        level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS, 0.25f, 1.8f);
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
