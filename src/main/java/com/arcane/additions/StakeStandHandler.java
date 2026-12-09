package com.arcane.additions;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the scarecrow of the Resonance Stake in sync. The scarecrow is built from block display entities
 * (they are not living entities, so spells and mobs cannot target, hit or break them).
 * It vanishes once the stake is used up or expired.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class StakeStandHandler {
    /** Stored on the caster: the scoreboard tag shared by all parts of their scarecrow. */
    public static final String STAND_KEY = "aa_stake_stand";
    /** Stored on each scarecrow part: game time when it must disappear. */
    public static final String STAND_END = "aa_stand_end";

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide) return;
        CompoundTag t = v.getPersistentData();
        // The caster: once the stake effect is gone (used or expired), remove the scarecrow.
        if (t.contains(STAND_KEY) && v.level() instanceof ServerLevel sl
                && t.getLong(ArcaneHandler.STAKE_END) <= sl.getGameTime()) {
            remove(sl, v);
        }
    }

    /** Safety net: every two seconds, remove scarecrow parts that outlived their time (for example after a logout). */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl)) return;
        long now = sl.getGameTime();
        if (now % 40 != 0) return;
        List<Entity> expired = new ArrayList<>();
        for (Entity en : sl.getAllEntities()) {
            if (en instanceof Display.BlockDisplay) {
                CompoundTag d = en.getPersistentData();
                if (d.contains(STAND_END) && now >= d.getLong(STAND_END)) {
                    expired.add(en);
                }
            }
        }
        for (Entity en : expired) {
            en.discard();
        }
    }

    /** Removes the scarecrow of the given caster (if any) with a little puff of particles. */
    public static void remove(ServerLevel sl, LivingEntity caster) {
        CompoundTag t = caster.getPersistentData();
        String tag = t.getString(STAND_KEY);
        t.remove(STAND_KEY);
        if (tag.isEmpty()) return;
        double x = t.getDouble(ArcaneHandler.STAKE_X);
        double y = t.getDouble(ArcaneHandler.STAKE_Y);
        double z = t.getDouble(ArcaneHandler.STAKE_Z);
        List<Display.BlockDisplay> parts = sl.getEntitiesOfClass(Display.BlockDisplay.class,
                new AABB(x - 3, y - 2, z - 3, x + 3, y + 4, z + 3), p -> p.getTags().contains(tag));
        for (Display.BlockDisplay p : parts) {
            p.discard();
        }
        sl.sendParticles(ParticleTypes.POOF, x, y + 1.0, z, 15, 0.3, 0.5, 0.3, 0.02);
        sl.sendParticles(ParticleTypes.END_ROD, x, y + 1.0, z, 12, 0.3, 0.5, 0.3, 0.05);
    }
}
