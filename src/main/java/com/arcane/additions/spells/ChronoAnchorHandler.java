package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keeps the anchor of the Chrono Anchor spell in the player's persistent data and brings the player back to it. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class ChronoAnchorHandler {
    private static final String KEY = "aa_anchor";

    public static void set(ServerPlayer p, int delayTicks) {
        CompoundTag t = new CompoundTag();
        t.putDouble("x", p.getX());
        t.putDouble("y", p.getY());
        t.putDouble("z", p.getZ());
        t.putString("dim", p.level().dimension().location().toString());
        t.putFloat("hp", p.getHealth());
        t.putInt("food", p.getFoodData().getFoodLevel());
        t.putLong("end", p.level().getGameTime() + delayTicks);
        p.getPersistentData().put(KEY, t);
        effect(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 0.8F);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (!p.getPersistentData().contains(KEY, 10)) return;
        CompoundTag t = p.getPersistentData().getCompound(KEY);
        long now = p.level().getGameTime();
        if (now >= t.getLong("end")) {
            rewind(p, t);
            return;
        }
        // the anchor shows as a ring of particles, but only in its own dimension
        if (p.tickCount % 5 == 0 && p.level().dimension().location().toString().equals(t.getString("dim"))) {
            double ax = t.getDouble("x"), ay = t.getDouble("y"), az = t.getDouble("z");
            double a = (now % 40) / 40.0 * Math.PI * 2;
            p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, ax + Math.cos(a) * 0.6, ay + 0.1, az + Math.sin(a) * 0.6, 2, 0.05, 0.4, 0.05, 0.01);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, ax, ay + 1.0 + Math.sin(now * 0.2) * 0.3, az, 1, 0.1, 0.1, 0.1, 0.0);
        }
    }

    private static void rewind(ServerPlayer p, CompoundTag t) {
        p.getPersistentData().remove(KEY);
        ResourceKey<net.minecraft.world.level.Level> key =
                ResourceKey.create(Registries.DIMENSION, new ResourceLocation(t.getString("dim")));
        ServerLevel target = p.server.getLevel(key);
        if (target == null) return;
        double x = t.getDouble("x"), y = t.getDouble("y"), z = t.getDouble("z");
        effect(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 1.4F);
        p.teleportTo(target, x, y, z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0F;
        p.clearFire();
        float hp = t.getFloat("hp");
        if (p.getHealth() < hp) p.setHealth(Math.min(hp, p.getMaxHealth()));
        int food = t.getInt("food");
        if (p.getFoodData().getFoodLevel() < food) p.getFoodData().setFoodLevel(food);
        effect(target, x, y, z, 1.4F);
        p.displayClientMessage(Component.translatable("ui.arcane_additions.anchor.back"), true);
    }

    private static void effect(ServerLevel level, double x, double y, double z, float pitch) {
        level.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, pitch);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y + 1, z, 40, 0.5, 0.8, 0.5, 0.15);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) p.getPersistentData().remove(KEY);
    }
}
