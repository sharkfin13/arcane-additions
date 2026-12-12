package com.arcane.additions.forms;

import com.arcane.additions.ArcaneAdditions;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Rules of the two forms: damage taken, no casting as the Golem, expiry, and keeping the clients in sync. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class FormHandler {

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        int form = p.getPersistentData().getInt(FormState.KEY);
        if (form != FormState.NONE) {
            if (FormState.current(p) == FormState.NONE) {
                FormState.clear(p);
                p.displayClientMessage(Component.translatable("ui.arcane_additions.form_ended"), true);
                return;
            }
            FormState.ensure(p, form);
            if (p.tickCount % 40 == 0) FormNet.broadcast(p, form);
        } else if (p.tickCount % 20 == 0) {
            FormState.ensure(p, FormState.NONE);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int form = FormState.current(p);
        if (form == FormState.NONE) return;
        DamageSource src = e.getSource();
        boolean magic = isMagic(src);
        float amount = e.getAmount();
        if (form == FormState.GOLEM) {
            if (magic) amount *= FormState.GOLEM_MAGIC_TAKEN;
            else if (isPhysical(src)) amount *= FormState.GOLEM_PHYSICAL_TAKEN;
        } else if (form == FormState.WITCH) {
            if (!magic && isPhysical(src)) amount *= FormState.WITCH_PHYSICAL_TAKEN;
        }
        e.setAmount(amount);
    }

    @SubscribeEvent
    public static void onPreCast(SpellPreCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        if (FormState.current(p) != FormState.GOLEM) return;
        String id = e.getSpellId();
        if (id != null && (id.endsWith("golem_form") || id.endsWith("witch_form"))) return; // the way back out of the form
        e.setCanceled(true);
        if (p instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("ui.arcane_additions.golem_no_magic"), true);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getPersistentData().getInt(FormState.KEY) != FormState.NONE) {
            FormState.clear(p);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) resync(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) resync(p);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) resync(p);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer) {
            int form = FormState.current(target);
            if (form != FormState.NONE) FormNet.sendTo(viewer, target.getUUID(), form);
        }
    }

    private static void resync(ServerPlayer p) {
        int form = FormState.current(p);
        FormState.ensure(p, form);
        FormNet.broadcast(p, form);
    }

    private static boolean isMagic(DamageSource src) {
        try {
            if (src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC) || src.is(DamageTypes.DRAGON_BREATH)) return true;
            // spells of Iron's Spells 'n Spellbooks (and other addons) use their own damage types
            String ns = src.typeHolder().unwrapKey().map(k -> k.location().getNamespace()).orElse("");
            if (ns.equals("irons_spellbooks") || ns.equals("arcane_additions")) return true;
            return src.getClass().getName().contains("ironsspellbooks");
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isPhysical(DamageSource src) {
        return !src.is(DamageTypeTags.BYPASSES_ARMOR) && !src.is(DamageTypeTags.IS_FIRE) && !src.is(DamageTypeTags.IS_EXPLOSION);
    }
}
