package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Server side of Soundless Veil. Keeps the zones, removes them when their time is up, tells every client where the
 * zones are (the clients silence the sounds) and cancels the game events (vibrations) that happen inside a zone, which
 * is what Wardens, sculk sensors and sculk shriekers listen to.
 * So that it is easy to see whether and where a zone is: its surface is drawn with a dense layer of violet dust, there
 * is a bright ring on the ground and one at the equator, columns of light stand on the ground ring, everybody inside
 * sees the seconds left above the hotbar, and when it ends there is a sound and a message.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class SoundlessVeilHandler {
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.62F, 0.5F, 0.95F), 1.8F);
    private static final DustParticleOptions RING = new DustParticleOptions(new Vector3f(0.85F, 0.75F, 1.0F), 2.4F);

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
        // the cast sound is played before the zone exists, so that it can still be heard
        level.playSound(null, x, y, z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.9F, 0.6F);
        ZONES.add(new Zone(level.dimension().location().toString(), x, y, z, radius, level.getGameTime() + ticks));
        sendAll(level.getServer());
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, y, z) <= (double) radius * radius) {
                p.displayClientMessage(Component.translatable("ui.arcane_additions.veil.started", Math.round(ticks / 20.0)), true);
            }
        }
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

    private static final List<Object[]> ended = new ArrayList<>();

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
            if (level == null) {
                it.remove();
                removed = true;
                continue;
            }
            if (level.getGameTime() >= z.end) {
                it.remove();
                removed = true;
                ended.add(new Object[]{level, z});
                continue;
            }
            if (tick % 3 == 0) drawSurface(level, z);
            if (tick % 10 == 0) {
                long left = Math.max(0, z.end - level.getGameTime());
                for (ServerPlayer p : level.players()) {
                    if (p.distanceToSqr(z.x, z.y, z.z) <= (double) z.radius * z.radius) {
                        p.displayClientMessage(Component.translatable("ui.arcane_additions.veil.inside", (left + 19) / 20), true);
                    }
                }
            }
        }
        // zones that just ran out: a sound and a message (the zone is already gone, so the sound can be heard)
        for (Object[] o : ended) {
            ServerLevel level = (ServerLevel) o[0];
            Zone z = (Zone) o[1];
            level.playSound(null, z.x, z.y, z.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.4F);
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(z.x, z.y, z.z) <= (double) z.radius * z.radius) {
                    p.displayClientMessage(Component.translatable("ui.arcane_additions.veil.ended"), true);
                }
            }
        }
        ended.clear();
        // clients drop a zone by themselves a few seconds after the last message, so a message every second keeps it alive
        if (removed || tick % 20 == 0 || (hadZones && ZONES.isEmpty())) {
            sendAll(server);
        }
        hadZones = !ZONES.isEmpty();
    }

    /**
     * The zone must be easy to see: a dense layer of dust on the whole sphere, a bright ring where the sphere meets the
     * ground (a little above it), a bright ring at the equator, and columns of light standing on the ground ring.
     */
    private static void drawSurface(ServerLevel level, Zone z) {
        var rnd = level.getRandom();
        double area = 4 * Math.PI * z.radius * z.radius;
        int n = (int) Math.min(260, 40 + area / 5);
        for (int i = 0; i < n; i++) {
            double u = rnd.nextDouble() * 2 - 1;
            double a = rnd.nextDouble() * Math.PI * 2;
            double s = Math.sqrt(1 - u * u);
            level.sendParticles(DUST, z.x + s * Math.cos(a) * z.radius, z.y + u * z.radius, z.z + s * Math.sin(a) * z.radius, 1, 0, 0, 0, 0);
        }
        int ringN = (int) Math.min(140, 24 + z.radius * 6);
        double phase = (level.getGameTime() % 60) / 60.0 * Math.PI * 2 / ringN;
        for (int i = 0; i < ringN; i++) {
            double b = i * Math.PI * 2 / ringN + phase;
            double cx = Math.cos(b) * z.radius, cz = Math.sin(b) * z.radius;
            // the ring on the ground (the feet of the caster) and the ring at the equator, which is a little higher
            level.sendParticles(RING, z.x + cx, z.y - 0.3, z.z + cz, 1, 0, 0, 0, 0);
            level.sendParticles(RING, z.x + cx, z.y + 1.2, z.z + cz, 1, 0, 0, 0, 0);
        }
        // eight columns of light on the ground ring
        for (int k = 0; k < 8; k++) {
            double b = k * Math.PI / 4;
            double cx = Math.cos(b) * z.radius, cz = Math.sin(b) * z.radius;
            for (int h = 0; h < 6; h++) {
                level.sendParticles(ParticleTypes.END_ROD, z.x + cx, z.y - 0.3 + h * 0.5 + rnd.nextDouble() * 0.3, z.z + cz, 1, 0.02, 0.0, 0.02, 0.0);
            }
        }
        level.sendParticles(ParticleTypes.ASH, z.x, z.y + 0.5, z.z, 6, z.radius * 0.4, 0.8, z.radius * 0.4, 0.0);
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
        ended.clear();
        hadZones = false;
    }
}
