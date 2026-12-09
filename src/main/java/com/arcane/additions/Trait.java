package com.arcane.additions;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/** The passive "constitutions" (traits) a player can be born with. They are permanent and survive death. */
public enum Trait {
    /** Casting spells in quick succession makes them cheaper. */
    ACCUMULATE("accumulate"),
    /** Spells are one level stronger, but each cast hurts a little. */
    RECOIL("recoil"),
    /** Less maximum mana, more spell power. */
    PAWN("pawn"),
    /** Stronger alone, weaker in a crowd. */
    LONE("lone"),
    /** Standing still restores mana. */
    STILL("still"),
    /** Damage you deal is banked and pays part of your next spell. */
    LEDGER("ledger");

    /** Forge keeps this sub-tag of a player's persistent data across death. */
    private static final String PERSISTED = "PlayerPersisted";
    private static final String KEY_TRAITS = "aa_traits";
    private static final String KEY_ROLLED = "aa_rolled";

    public final String id;

    Trait(String id) {
        this.id = id;
    }

    public MutableComponent displayName() {
        return Component.translatable("trait.arcane_additions." + id);
    }

    public MutableComponent description() {
        return Component.translatable("trait.arcane_additions." + id + ".desc");
    }

    // ---- storage ----

    public static CompoundTag persisted(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(PERSISTED, 10)) {
            root.put(PERSISTED, new CompoundTag());
        }
        return root.getCompound(PERSISTED);
    }

    public static boolean has(Player p, Trait t) {
        String s = persisted(p).getString(KEY_TRAITS);
        if (s.isEmpty()) return false;
        return ("," + s + ",").contains("," + t.id + ",");
    }

    public static List<Trait> get(Player p) {
        List<Trait> list = new ArrayList<>();
        String s = persisted(p).getString(KEY_TRAITS);
        if (s.isEmpty()) return list;
        for (String part : s.split(",")) {
            for (Trait t : values()) {
                if (t.id.equals(part)) list.add(t);
            }
        }
        return list;
    }

    public static void set(Player p, List<Trait> traits) {
        StringBuilder sb = new StringBuilder();
        for (Trait t : traits) {
            if (sb.length() > 0) sb.append(',');
            sb.append(t.id);
        }
        persisted(p).putString(KEY_TRAITS, sb.toString());
    }

    public static boolean rolled(Player p) {
        return persisted(p).getBoolean(KEY_ROLLED);
    }

    public static void setRolled(Player p, boolean value) {
        persisted(p).putBoolean(KEY_ROLLED, value);
    }
}
