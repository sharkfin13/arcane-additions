package com.arcane.additions.compat;

import com.arcane.additions.compat.epicfight.EfCommon;
import com.arcane.additions.mobs.BossMob;
import com.arcane.additions.mobs.LabyrinthMinotaur;
import net.minecraftforge.fml.ModList;

/**
 * The only place the rest of the addon talks to Epic Fight through. Epic Fight is optional: these methods do
 * nothing when it is not installed, and no Epic Fight class is ever loaded then.
 */
public final class EpicFightHooks {
    public static final String MODID = "epicfight";
    private static Boolean loaded;

    private EpicFightHooks() {
    }

    public static boolean loaded() {
        if (loaded == null) loaded = ModList.get() != null && ModList.get().isLoaded(MODID);
        return loaded;
    }

    /** The Minotaur started an attack or state (server side): play its Epic Fight animation. */
    public static void minotaurState(LabyrinthMinotaur boss, int state) {
        if (loaded() && !boss.level().isClientSide) EfCommon.minotaurState(boss, state);
    }

    /** A boss started an attack (server side): play its Epic Fight animation. */
    public static void bossAction(BossMob boss, int action) {
        if (loaded() && !boss.level().isClientSide) EfCommon.bossAction(boss, action);
    }
}
