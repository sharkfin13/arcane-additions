package com.arcane.additions.spells;

import java.util.ArrayList;
import java.util.List;

/** Client side: the silent zones the server told us about. A list is trusted for 3 seconds, then forgotten. */
public final class SoundlessVeilClientData {
    private static volatile List<SoundlessVeilNet.Entry> zones = new ArrayList<>();
    private static volatile long received;

    private SoundlessVeilClientData() {}

    public static void set(List<SoundlessVeilNet.Entry> list) {
        zones = list;
        received = System.currentTimeMillis();
    }

    /** Is this spot inside a silent zone of the given dimension? */
    public static boolean inside(String dimension, double x, double y, double z) {
        List<SoundlessVeilNet.Entry> list = zones;
        if (list.isEmpty()) return false;
        if (System.currentTimeMillis() - received > 3000) return false;
        for (SoundlessVeilNet.Entry e : list) {
            if (!e.dim().equals(dimension)) continue;
            double dx = x - e.x(), dy = y - e.y(), dz = z - e.z();
            if (dx * dx + dy * dy + dz * dz <= (double) e.radius() * e.radius()) return true;
        }
        return false;
    }
}
