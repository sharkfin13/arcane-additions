package com.arcane.additions.forms.client;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Asks Epic Fight (by name, so the build does not depend on it) about a player: battle mode and facing. */
public final class FormEf {
    private static Method getPatch;
    private static Method isBattle;
    private static Class<?> patchClass;
    private static Field useYRot, yRot, yRotO;
    private static boolean looked;
    private static boolean broken;
    private static boolean fieldsBroken;

    private FormEf() {}

    private static Object patch(Player p) throws Exception {
        if (!looked) {
            looked = true;
            patchClass = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
            Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
            getPatch = caps.getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class);
            isBattle = patchClass.getMethod("isEpicFightMode");
        }
        return getPatch.invoke(null, p, patchClass);
    }

    public static boolean battle(Player p) {
        if (broken) return false;
        try {
            Object patch = patch(p);
            return patch != null && (Boolean) isBattle.invoke(patch);
        } catch (Throwable t) {
            broken = true;
            return false;
        }
    }

    /**
     * In battle mode Epic Fight turns the model of the player on its own (for example towards the target while it
     * attacks) while the vanilla body direction stays behind. This gives the direction Epic Fight draws its model with,
     * or the given vanilla one when Epic Fight does not turn the model.
     */
    public static float bodyYaw(Player p, float partial, float vanilla) {
        if (broken || fieldsBroken) return vanilla;
        try {
            Object patch = patch(p);
            if (patch == null || !(Boolean) isBattle.invoke(patch)) return vanilla;
            if (useYRot == null) {
                useYRot = patchClass.getDeclaredField("useModelYRot");
                yRot = patchClass.getDeclaredField("modelYRot");
                yRotO = patchClass.getDeclaredField("modelYRotO");
                useYRot.setAccessible(true);
                yRot.setAccessible(true);
                yRotO.setAccessible(true);
            }
            if (!useYRot.getBoolean(patch)) return vanilla;
            return Mth.rotLerp(partial, yRotO.getFloat(patch), yRot.getFloat(patch));
        } catch (Throwable t) {
            fieldsBroken = true;
            return vanilla;
        }
    }
}
