package com.arcane.additions.forms.client;

import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/** Asks Epic Fight (by name, so the build does not depend on it) whether a player is in its battle mode. */
public final class FormEf {
    private static Method getPatch;
    private static Method isBattle;
    private static Class<?> patchClass;
    private static boolean looked;
    private static boolean broken;

    private FormEf() {}

    public static boolean battle(Player p) {
        if (broken) return false;
        try {
            if (!looked) {
                looked = true;
                patchClass = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
                Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                getPatch = caps.getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class);
                isBattle = patchClass.getMethod("isEpicFightMode");
            }
            Object patch = getPatch.invoke(null, p, patchClass);
            return patch != null && (Boolean) isBattle.invoke(patch);
        } catch (Throwable t) {
            broken = true;
            return false;
        }
    }
}
