package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Server side of Soundless Veil. Keeps the zones, removes them when their time is up, tells every client where the
 * zones are (the clients silence the sounds) and cancels the game events (vibrations) that happen inside a zone, which
 * is what Wardens, sculk sensors and sculk shriekers listen to.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class SoundlessVeilHandler {
    public static class Zone {
        public final String dim;
        public final double x, y, z;
        public final float radius;
        public final long end;

        Zone(String dim, double x, double y, double z, float radius, long end) {
            this.dim = dim;
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = radius;
            this.end = end;
        }

        public boolean contains(String dimension, double px, double py, double pz) {
            if (!dim.equals(dimension)) return false;
            double dx = px - x, dy = py - y, dz = pz - z;
            return dx * dx + dy * dy + dz * dz <= (double) radius * radius;
        }
    }

    private static final List<Zone> ZONES = new ArrayList<>();
    private static boolean hadZones;

    public static void add(ServerLevel level, double x, double y, double z, float radius, int ticks) {
        ZONES.add(new Zone(level.dimension().location().toString(), x, y, z, radius, level.getGameTime() + ticks));
        level.playSound(null, x, y, z, net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 0.6F);
        sendAll(level.getServer());
    }

    private static void sendAll(net.minecraft.server.MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<SoundlessVeilNet.Entry> mine = new ArrayList<>();
            String dim = p.level().dimension().location().toString();
            for (Zone z : ZONES) {
                if (z.dim.equals(dim)) mine.add(new SoundlessVeilNet.Entry(z.dim, z.x, z.y, z.z, z.radius));
            }
            SoundlessVeilNet.send(p, mine);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        if (ZONES.isEmpty() && !hadZones) return;
        long tick = server.getTickCount();
        boolean removed = false;
        for (Iterator<Zone> it = ZONES.iterator(); it.hasNext(); ) {
            Zone z = it.next();
            ServerLevel level = null;
            for (ServerLevel l : server.getAllLevels()) {
                if (l.dimension().location().toString().equals(z.dim)) {
                    level = l;
                    break;
                }
            }
            if (level == null || level.getGameTime() >= z.end) {
                it.remove();
                removed = true;
                continue;
            }
            // the edge of the zone shows as a slow ring of grey smoke at the height of the centre
            if (tick % 10 == 0) {
                double a = (tick % 80) / 80.0 * Math.PI * 2;
                for (int k = 0; k < 3; k++) {
                    double b = a + k * Math.PI * 2 / 3;
                    level.sendParticles(ParticleTypes.ASH, z.x + Math.cos(b) * z.radius, z.y, z.z + Math.sin(b) * z.radius, 3, 0.2, 0.6, 0.2, 0.0);
                }
                level.sendParticles(ParticleTypes.ASH, z.x, z.y + 0.5, z.z, 4, z.radius * 0.4, 0.8, z.radius * 0.4, 0.0);
            }
        }
        // clients drop a zone by themselves a few seconds after the last message, so a message every second keeps it alive
        if (removed || tick % 20 == 0 || (hadZones && ZONES.isEmpty())) {
            sendAll(server);
        }
        hadZones = !ZONES.isEmpty();
    }

    /** A vibration that happens inside a zone is never sent. */
    @SubscribeEvent
    public static void onGameEvent(VanillaGameEvent e) {
        if (ZONES.isEmpty()) return;
        Vec3 pos = e.getEventPosition();
        String dim = e.getLevel().dimension().location().toString();
        for (Zone z : ZONES) {
            if (z.contains(dim, pos.x, pos.y, pos.z)) {
                e.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        ZONES.clear();
        hadZones = false;
    }
}
