package com.arcane.additions.mobs;

import com.arcane.additions.ArcaneAdditions;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Nobody teleports out of a boss fight. A survival player near a fighting boss cannot use /tp, /spreadplayers, ender
 * pearls, chorus fruit, portals or teleport spells; any other sudden jump is undone on the next tick. Creative and
 * spectator players are left alone, and the lock ends as soon as the boss dies, gives up or is far away.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class BossTpLock {
    public static final double RANGE = 64.0;
    /** Further than this in one tick is a teleport: nothing walks, falls or flies that fast. */
    private static final double JUMP = 7.0;
    private static final Set<String> TELEPORT_SPELLS = Set.of("irons_spellbooks:teleport", "irons_spellbooks:frost_step",
            "irons_spellbooks:blood_step", "irons_spellbooks:recall", "irons_spellbooks:portal");

    private static final class Lock {
        ServerPlayer player;
        ResourceKey<Level> dimension;
        Vec3 pos;
        int until;
    }

    private static final Map<UUID, Lock> LOCKS = new HashMap<>();

    /** Called every tick by a fighting boss for the players around it. */
    static void hold(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive() || p.getServer() == null) return;
        Lock lock = LOCKS.get(p.getUUID());
        if (lock == null || lock.player != p) {
            lock = new Lock();
            lock.player = p;
            lock.dimension = p.level().dimension();
            lock.pos = p.position();
            LOCKS.put(p.getUUID(), lock);
        }
        lock.until = p.getServer().getTickCount() + 5;
    }

    private static boolean locked(Entity e) {
        if (!(e instanceof ServerPlayer p) || p.isCreative() || p.isSpectator() || !p.isAlive()) return false;
        Lock lock = LOCKS.get(p.getUUID());
        return lock != null && lock.player == p;
    }

    private static void warn(Entity e) {
        if (e instanceof ServerPlayer p) {
            p.displayClientMessage(Component.literal("ボスの力でTPが封じられている！").withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || LOCKS.isEmpty()) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (Iterator<Lock> it = LOCKS.values().iterator(); it.hasNext(); ) {
            Lock lock = it.next();
            ServerPlayer p = lock.player;
            if (server.getTickCount() > lock.until || p.isRemoved() || !p.isAlive() || p.hasDisconnected()
                    || p.isCreative() || p.isSpectator()) {
                it.remove();
                continue;
            }
            boolean moved = p.level().dimension() != lock.dimension || p.position().distanceToSqr(lock.pos) > JUMP * JUMP;
            if (!moved) {
                lock.pos = p.position();
                continue;
            }
            ServerLevel back = server.getLevel(lock.dimension);
            if (back == null) {
                it.remove();
                continue;
            }
            p.stopRiding();
            p.teleportTo(back, lock.pos.x, lock.pos.y, lock.pos.z, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
            warn(p);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCommand(EntityTeleportEvent.TeleportCommand e) {
        if (locked(e.getEntity())) {
            e.setCanceled(true);
            warn(e.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpread(EntityTeleportEvent.SpreadPlayersCommand e) {
        if (locked(e.getEntity())) {
            e.setCanceled(true);
            warn(e.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPearl(EntityTeleportEvent.EnderPearl e) {
        if (locked(e.getPlayer())) {
            e.setCanceled(true);
            warn(e.getPlayer());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onChorus(EntityTeleportEvent.ChorusFruit e) {
        if (locked(e.getEntityLiving())) {
            e.setCanceled(true);
            warn(e.getEntityLiving());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTravel(EntityTravelToDimensionEvent e) {
        if (locked(e.getEntity())) {
            e.setCanceled(true);
            warn(e.getEntity());
        }
    }

    /** Stopped before the cast, so no mana is spent on a teleport that would be undone. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPreCast(SpellPreCastEvent e) {
        if (TELEPORT_SPELLS.contains(e.getSpellId()) && locked(e.getEntity())) {
            e.setCanceled(true);
            warn(e.getEntity());
        }
    }
}
