package com.arcane.additions.forms;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** What the client knows about the forms of the players around it (no client-only classes in here). */
public final class FormClientData {
    private static final Map<UUID, Integer> FORMS = new ConcurrentHashMap<>();

    private FormClientData() {}

    public static void set(UUID id, int form) {
        if (form == FormState.NONE) FORMS.remove(id);
        else FORMS.put(id, form);
    }

    public static int get(UUID id) {
        return FORMS.getOrDefault(id, FormState.NONE);
    }

    public static void clear() {
        FORMS.clear();
    }
}
