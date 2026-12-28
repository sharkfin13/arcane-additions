package com.arcane.additions.anime;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** What a client knows about who is transformed into what (no client-only classes in here). */
public final class MorphData {
    /** type and target/targetId/name are only used by Toga's disguise. */
    public record Look(String kind, String type, UUID target, int targetId, String name) {}

    private static final Map<UUID, Look> LOOKS = new ConcurrentHashMap<>();

    private MorphData() {}

    public static void set(UUID who, Look look) {
        if (look.kind().isEmpty()) LOOKS.remove(who);
        else LOOKS.put(who, look);
    }

    public static Look get(UUID who) {
        return LOOKS.get(who);
    }

    public static void clear() {
        LOOKS.clear();
    }
}
