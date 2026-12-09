package com.arcane.additions;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Keeps the scarecrow of the Resonance Stake in sync: it vanishes once the stake is used up or expired. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class StakeStandHandler {
    /** Stored on the caster: UUID of their scarecrow. */
    public static final String STAND_KEY = "aa_stake_stand";
    /** Stored on the scarecrow itself: game time when it must disappear. */
    public static final String STAND_END = "aa_stand_end";

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide) return;
        CompoundTag t = v.getPersistentData();
        long now = v.level().getGameTime();

        // The scarecrow itself: safety net so it never lingers.
        if (t.contains(STAND_END) && now >= t.getLong(STAND_END)) {
            v.discard();
            return;
        }
        // The caster: once the stake effect is gone (used or expired), remove the scarecrow.
        if (t.contains(STAND_KEY) && v.level() instanceof ServerLevel sl && t.getLong(ArcaneHandler.STAKE_END) <= now) {
            remove(sl, t);
        }
    }

    /** Removes the scarecrow of the given caster data (if any) with a little puff of particles. */
    public static void remove(ServerLevel sl, CompoundTag casterData) {
        try {
            Entity stand = sl.getEntity(UUID.fromString(casterData.getString(STAND_KEY)));
            if (stand != null) {
                sl.sendParticles(ParticleTypes.POOF, stand.getX(), stand.getY() + 1.0, stand.getZ(), 15, 0.3, 0.5, 0.3, 0.02);
                sl.sendParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 1.0, stand.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
                stand.discard();
            }
        } catch (IllegalArgumentException ignored) {
        }
        casterData.remove(STAND_KEY);
    }
}
