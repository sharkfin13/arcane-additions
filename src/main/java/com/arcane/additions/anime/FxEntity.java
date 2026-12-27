package com.arcane.additions.anime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** A jutsu drawn as a 3D shape. It only looks: no collision, never saved, gone as soon as its spell stops moving it. */
public class FxEntity extends Entity {
    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    /** Id of the entity the shape sticks to, or -1. */
    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);

    private int idle = 0;

    public FxEntity(EntityType<? extends FxEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public void set(String kind, float size, int color, int host) {
        entityData.set(KIND, kind);
        entityData.set(SIZE, size);
        entityData.set(COLOR, color);
        entityData.set(HOST, host);
    }

    /** Called by the spell every tick it wants the shape to stay. */
    public void touch() {
        idle = 0;
    }

    public String kind() { return entityData.get(KIND); }
    public float size() { return entityData.get(SIZE); }
    public int color() { return entityData.get(COLOR); }
    public int host() { return entityData.get(HOST); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && ++idle > 3) discard();
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(KIND, "");
        entityData.define(SIZE, 1.0F);
        entityData.define(COLOR, 0xFFFFFF);
        entityData.define(HOST, -1);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
