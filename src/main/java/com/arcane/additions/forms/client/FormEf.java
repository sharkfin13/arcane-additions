package com.arcane.additions.forms.client;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Asks Epic Fight (by name, so the build does not depend on it) about a player: battle mode, facing and attacks. */
public final class FormEf {
    private static Method getPatch;
    private static Method isBattle;
    private static Class<?> patchClass;
    private static Field useYRot, yRot, yRotO;
    private static boolean looked;
    private static boolean broken;
    private static boolean fieldsBroken;

    // attack state
    private static Method getState, inaction, getAnimator, getPlayerFor, getAnimation, accessorGet, elapsed, totalTime;
    private static boolean stateLooked;
    private static boolean stateBroken;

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

    /** True while Epic Fight's attack detection can be used; when false the normal swing detection stays in charge. */
    public static boolean attackReadable() {
        return !broken && !stateBroken;
    }

    private static void lookState() throws Exception {
        if (stateLooked) return;
        stateLooked = true;
        Class<?> living = Class.forName("yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch");
        getState = living.getMethod("getEntityState");
        inaction = Class.forName("yesman.epicfight.api.animation.types.EntityState").getMethod("inaction");
        getAnimator = living.getMethod("getAnimator");
        Class<?> accessor = Class.forName("yesman.epicfight.api.asset.AssetAccessor");
        getPlayerFor = Class.forName("yesman.epicfight.api.animation.Animator").getMethod("getPlayerFor", accessor);
        Class<?> animPlayer = Class.forName("yesman.epicfight.api.animation.AnimationPlayer");
        getAnimation = animPlayer.getMethod("getAnimation");
        elapsed = animPlayer.getMethod("getElapsedTime");
        accessorGet = accessor.getMethod("get");
        totalTime = Class.forName("yesman.epicfight.api.animation.types.DynamicAnimation").getMethod("getTotalTime");
    }

    /** Is the player playing an action of Epic Fight (an attack, a skill, a dodge)? It is true from the first frame of it. */
    public static boolean acting(Player p) {
        if (broken || stateBroken) return false;
        try {
            Object patch = patch(p);
            if (patch == null) return false;
            lookState();
            Object state = getState.invoke(patch);
            return state != null && (Boolean) inaction.invoke(state);
        } catch (Throwable t) {
            stateBroken = true;
            return false;
        }
    }

    private static Object animationPlayer(Player p) throws Exception {
        Object patch = patch(p);
        if (patch == null) return null;
        Object animator = getAnimator.invoke(patch);
        if (animator == null) return null;
        return getPlayerFor.invoke(animator, new Object[]{null});
    }

    /** Identity of the animation Epic Fight is playing for the player (0 when unknown); it changes with every hit of a combo. */
    public static int animation(Player p) {
        if (broken || stateBroken || !stateLooked) return 0;
        try {
            Object player = animationPlayer(p);
            if (player == null) return 0;
            Object acc = getAnimation.invoke(player);
            if (acc == null) return 0;
            Object anim = accessorGet.invoke(acc);
            return anim == null ? 0 : System.identityHashCode(anim);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** How far Epic Fight's current animation has come (0..1), or -1 when that cannot be read. */
    public static float animationProgress(Player p) {
        if (broken || stateBroken || !stateLooked) return -1F;
        try {
            Object player = animationPlayer(p);
            if (player == null) return -1F;
            Object acc = getAnimation.invoke(player);
            if (acc == null) return -1F;
            Object anim = accessorGet.invoke(acc);
            if (anim == null) return -1F;
            float total = (Float) totalTime.invoke(anim);
            if (total <= 0.01F) return -1F;
            float t = (Float) elapsed.invoke(player);
            return Mth.clamp(t / total, 0F, 1F);
        } catch (Throwable t) {
            return -1F;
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
