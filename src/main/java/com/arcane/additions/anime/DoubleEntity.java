package com.arcane.additions.anime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/** The second self: it looks like the caster, follows, and fights what the caster fights. It is never saved. */
public class DoubleEntity extends PathfinderMob {
    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(DoubleEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private int left = 20 * 20;

    public DoubleEntity(EntityType<? extends DoubleEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER, Optional.empty());
    }

    public UUID ownerId() {
        return entityData.get(OWNER).orElse(null);
    }

    public void setup(LivingEntity owner, int ticks, float damage) {
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        left = ticks;
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
        setCustomName(owner.getName().copy());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setItemSlot(slot, owner.getItemBySlot(slot).copy());
            setDropChance(slot, 0F); // copies must never be dropped
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        LivingEntity owner = ownerId() != null && sl.getEntity(ownerId()) instanceof LivingEntity o ? o : null;
        if (--left <= 0 || owner == null || !owner.isAlive()) {
            sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 30, 0.3, 0.6, 0.3, 0.05);
            discard();
            return;
        }
        if (tickCount % 10 != 0) return;
        LivingEntity wanted = owner.getLastHurtMob();
        if (!fair(owner, wanted)) wanted = owner.getLastHurtByMob();
        if (!fair(owner, wanted)) wanted = getLastHurtByMob();
        setTarget(fair(owner, wanted) ? wanted : null);
        if (getTarget() == null) {
            if (distanceToSqr(owner) > 400) teleportTo(owner.getX(), owner.getY(), owner.getZ());
            else if (distanceToSqr(owner) > 16) getNavigation().moveTo(owner, 1.2);
        }
    }

    private boolean fair(LivingEntity owner, LivingEntity t) {
        return t != null && t != this && t.isAlive() && !AnimeHandler.friendly(owner, t) && distanceToSqr(t) < 900;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected void dropEquipment() {
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
    }
}
