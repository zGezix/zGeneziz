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
 * Arena Core ที่กางออกแล้ว — ตั้งอยู่กลางสนาม
 * ช่วงแรกจะเล่นสายฟ้า + โดมพลังงาน (วาดที่ client) แล้วโดมจางหาย ตัว Core ยังอยู่
 * OP ตี Core = ปิดสนาม / ถ้าสนามถูกลบจากที่อื่น Core จะหายเอง
 */
public class ArenaCoreEntity extends Entity {
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(ArenaCoreEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(ArenaCoreEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DEPLOY_TIME = SynchedEntityData.defineId(ArenaCoreEntity.class, EntityDataSerializers.INT);

    private String arenaName = "";

    public ArenaCoreEntity(EntityType<? extends ArenaCoreEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void deploy(ServerLevel level, ServerPlayer owner, BlockPos ground, int radius) {
        ArenaData data = ArenaData.get(level.getServer());
        String name;
        int n = data.all().size() + 1;
        do { name = "arena" + n++; } while (exists(data, name));
        int height = Math.max(12, Math.min(radius, 40));
        data.put(name, level.dimension(), ground.offset(-radius, -2, -radius), ground.offset(radius, height, radius));

        ArenaCoreEntity core = new ArenaCoreEntity(ModEntities.ARENA_CORE.get(), level);
        core.setPos(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5);
        core.arenaName = name;
        core.entityData.set(RADIUS, (float) radius);
        core.entityData.set(HEIGHT, (float) height);
        core.entityData.set(DEPLOY_TIME, (int) level.getGameTime());
        level.addFreshEntity(core);

        level.playSound(null, ground, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2f, 0.7f);
        level.playSound(null, ground, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.5f, 0.6f);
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

        // สายฟ้าฟาดรอบขอบโดมช่วงกำลังกาง (ภาพอย่างเดียว ไม่ทำดาเมจ ไม่จุดไฟ)
        if (age >= 10 && age <= 60 && age % 7 == 3) {
            float r = radius();
            double a = random.nextDouble() * Math.PI * 2;
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
            if (bolt != null) {
                bolt.moveTo(getX() + Math.cos(a) * r, getY(), getZ() + Math.sin(a) * r);
                bolt.setVisualOnly(true);
                sl.addFreshEntity(bolt);
            }
        }
        if (age == 15) sl.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 2f, 1.2f);
        if (age < 60 && age % 2 == 0) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 6, 0.6, 0.3, 0.6, 0.2);
        }

        // สนามถูกลบจากที่อื่น → Core หายเอง
        if (tickCount % 20 == 0 && !arenaName.isEmpty() && !exists(ArenaData.get(sl.getServer()), arenaName)) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.5, getZ(), 30, 0.5, 0.5, 0.5, 0.1);
            discard();
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        if (source.getEntity() instanceof ServerPlayer p && p.hasPermissions(2)) {
            ServerLevel sl = (ServerLevel) level();
            ArenaData.get(sl.getServer()).remove(arenaName);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 60, 1, 0.5, 1, 0.4);
            sl.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5f, 0.8f);
            p.displayClientMessage(Component.literal("ปิดสนาม " + arenaName + " แล้ว").withStyle(ChatFormatting.GRAY), true);
            discard();
            return true;
        }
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
