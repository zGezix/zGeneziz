package com.example.isekaistatus.core;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** เอฟเฟกต์ Counter Burst: ผลึกขาวระเบิดแตกกระจายรอบตัว + เสาแสง (ภาพวาดที่ client) */
public class BurstShatterEntity extends Entity {
    public static final int END = 34;
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(BurstShatterEntity.class, EntityDataSerializers.FLOAT);

    public BurstShatterEntity(EntityType<? extends BurstShatterEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(ServerLevel level, Vec3 pos, float radius) {
        BurstShatterEntity e = new BurstShatterEntity(ModEntities.BURST_SHATTER.get(), level);
        e.setPos(pos.x, pos.y, pos.z);
        e.entityData.set(RADIUS, radius);
        level.addFreshEntity(e);
    }

    public float radius() { return entityData.get(RADIUS); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > END) discard();
    }

    @Override
    protected void defineSynchedData() { entityData.define(RADIUS, 5f); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) { discard(); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this); }
}
