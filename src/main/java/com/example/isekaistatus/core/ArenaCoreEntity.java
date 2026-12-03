package com.example.isekaistatus.core;

import com.example.isekaistatus.arena.ArenaData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Arena Core ที่กางออกแล้ว (ชั่วคราว ~9 วินาที)
 * กางออก → โดมพลังงาน + สายฟ้า (วาดที่ client) → โดมจาง → Core ลอยขึ้น → ระเบิด → เศษล้อมรอบแล้วหายไป
 * สนามยังอยู่หลัง Core หาย (แก้/ลบได้จาก Arena Core: ย่อ + คลิกขวา)
 */
public class ArenaCoreEntity extends Entity {
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(ArenaCoreEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(ArenaCoreEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DEPLOY_TIME = SynchedEntityData.defineId(ArenaCoreEntity.class, EntityDataSerializers.INT);

    private String arenaName = "";
    private String preset = "none";

    public ArenaCoreEntity(EntityType<? extends ArenaCoreEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void deploy(ServerLevel level, ServerPlayer owner, BlockPos ground, int radius, int height, String wanted, String preset) {
        ArenaData data = ArenaData.get(level.getServer());
        String name = wanted == null ? "" : wanted.trim();
        if (name.isEmpty() || exists(data, name)) {
            String base = name.isEmpty() ? "arena" : name;
            int n = name.isEmpty() ? data.all().size() + 1 : 2;
            do { name = base + n++; } while (exists(data, name));
        }
        data.put(name, level.dimension(), ground.offset(-radius, -2, -radius), ground.offset(radius, height, radius));

        ArenaCoreEntity core = new ArenaCoreEntity(ModEntities.ARENA_CORE.get(), level);
        core.setPos(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5);
        core.arenaName = name;
        core.preset = preset == null ? "none" : preset;
        core.entityData.set(RADIUS, (float) radius);
        core.entityData.set(HEIGHT, (float) height);
        core.entityData.set(DEPLOY_TIME, (int) level.getGameTime());
        level.addFreshEntity(core);

        level.playSound(null, ground, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 0.8f);
        level.playSound(null, ground, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.5f, 0.7f);
        owner.displayClientMessage(Component.literal("§b⬡ สร้างสนามประลอง §f" + name + " §7(รัศมี " + radius + ")"), true);
    }

    private static boolean exists(ArenaData data, String name) {
        for (ArenaData.Arena a : data.all()) if (a.name().equals(name)) return true;
        return false;
    }

    public float radius() { return entityData.get(RADIUS); }
    public float height() { return entityData.get(HEIGHT); }
    public int deployTime() { return entityData.get(DEPLOY_TIME); }

    @Override
    protected void defineSynchedData() {
        entityData.define(RADIUS, 15f);
        entityData.define(HEIGHT, 16f);
        entityData.define(DEPLOY_TIME, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        long age = sl.getGameTime() - deployTime();

        if (age < 60 && age % 3 == 0) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 4, 0.6, 0.3, 0.6, 0.15);
        }
        if (age == 45 && !preset.equals("none") && !arenaName.isEmpty()) {
            String msg = com.example.isekaistatus.arena.ArenaStructures.place(sl.getServer(), arenaName, preset);
            ServerPlayerHolder.tell(sl, getX(), getY(), getZ(), msg);
        }
        if (age == 20) sl.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.3f);
        if (age == 95) sl.playSound(null, blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.7f, 1.8f);
        // ลอยขึ้นแล้วระเบิด (ภาพอย่างเดียว ไม่ทำลายบล็อก ไม่ทำดาเมจ)
        if (age == 118) {
            double y = getY() + 4.0;
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), y, getZ(), 1, 0, 0, 0, 0);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), y, getZ(), 60, 1.2, 0.6, 1.2, 0.5);
            sl.sendParticles(ParticleTypes.END_ROD, getX(), y, getZ(), 30, 0.3, 0.3, 0.3, 0.25);
            sl.playSound(null, getX(), y, getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.45f, 1.5f);
            sl.playSound(null, getX(), y, getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 0.7f);
        }
        if (age > 172) discard();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerable() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 256 * 256;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float r = Math.max(radius(), 2f) + 2f;
        return new AABB(getX() - r, getY() - 2, getZ() - r, getX() + r, getY() + Math.max(height(), r) + 2, getZ() + r);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        arenaName = tag.getString("Arena");
        entityData.set(RADIUS, tag.getFloat("Radius"));
        entityData.set(HEIGHT, tag.getFloat("Height"));
        entityData.set(DEPLOY_TIME, -100000); // โหลดโลกใหม่ ไม่ต้องเล่นโดมซ้ำ
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Arena", arenaName);
        tag.putFloat("Radius", radius());
        tag.putFloat("Height", height());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    public static float easeOut(float t) {
        t = Mth.clamp(t, 0f, 1f);
        float u = 1f - t;
        return 1f - u * u * u;
    }

    public Vec3 center() {
        return position();
    }
}

/** ส่งข้อความให้ผู้เล่นใกล้ๆ (OP) */
final class ServerPlayerHolder {
    static void tell(net.minecraft.server.level.ServerLevel sl, double x, double y, double z, String msg) {
        for (net.minecraft.server.level.ServerPlayer p : sl.players())
            if (p.hasPermissions(2) && p.distanceToSqr(x, y, z) < 64 * 64)
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("§b🏛 §f" + msg), true);
    }
}
