package com.arcane.additions.forms;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hitbox and eye height of the forms, on both sides: the Golem is tall and a little wider than a player (the eyes high
 * up), the Witch is small (narrow, short, the eyes low). Only standing and sneaking change; every other pose keeps its
 * normal size. The Golem is only 0.7 wide: a wider box caught on walls and in narrow gaps.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class FormSizeHandler {
    private static final Map<UUID, Integer> LAST = new ConcurrentHashMap<>();

    /** The form of the player as this side knows it: the server reads the saved state, the client the synced one. */
    private static int formOf(Player p) {
        try {
            int form = p.level().isClientSide ? FormClientData.get(p.getUUID()) : FormState.current(p);
            return form == FormState.GOLEM || form == FormState.WITCH ? form : FormState.NONE;
        } catch (RuntimeException e) {
            return FormState.NONE; // the player is still being built
        }
    }

    @SubscribeEvent
    public static void onSize(EntityEvent.Size e) {
        if (!(e.getEntity() instanceof Player p)) return;
        int form = formOf(p);
        if (form == FormState.NONE) return;
        Pose pose = e.getPose();
        boolean standing = pose == Pose.STANDING;
        boolean sneaking = pose == Pose.CROUCHING;
        if (!standing && !sneaking) return;
        if (form == FormState.GOLEM) {
            e.setNewSize(EntityDimensions.scalable(0.7F, standing ? 2.5F : 2.1F));
            e.setNewEyeHeight(standing ? 2.1F : 1.75F);
        } else {
            e.setNewSize(EntityDimensions.scalable(0.5F, standing ? 1.45F : 1.2F));
            e.setNewEyeHeight(standing ? 1.25F : 1.0F);
        }
    }

    /** When the form changes, the size is worked out again. */
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Player p = e.player;
        int form = formOf(p);
        Integer last = LAST.put(p.getUUID(), form);
        int before = last == null ? FormState.NONE : last;
        if (before != form) p.refreshDimensions();
    }
}
