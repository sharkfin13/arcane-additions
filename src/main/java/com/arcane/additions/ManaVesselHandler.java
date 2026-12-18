package com.arcane.additions;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.network.ClientboundSyncMana;
import io.redspace.ironsspellbooks.setup.Messages;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Works the Mana Vessels in a player's inventory.
 * <p>
 * The mana stored in the vessels is counted as the tail end of the player's own mana pool: while you carry them, your
 * maximum mana is raised by exactly what they hold, and the mana you have is "your own mana + what they hold".
 * Iron's Spells takes mana off that total when you cast, so the part that is yours goes first; only when your own
 * mana runs out does the total drop below what the vessels hold, and the difference is then taken out of the vessels
 * (that is what "own mana first" means). A tenth of every rise of the total (natural regeneration, potions) is
 * moved from your own mana into the vessels. Because Iron's regeneration speed depends on the maximum mana, the
 * regeneration of the player is lowered by the same factor so that carrying vessels does not make you regenerate faster.
 * If a vessel is dropped or put away, its mana leaves the pool with it (your own mana stays).
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class ManaVesselHandler {
    /** The stored mana that is counted in the pool right now (kept on the player). */
    private static final String ACC = "aa_vessel_acc";
    private static final float SHARE = 0.1F;
    private static final UUID MAX_ID = UUID.nameUUIDFromBytes("arcane_additions:vessel_max".getBytes(StandardCharsets.UTF_8));
    private static final UUID REGEN_ID = UUID.nameUUIDFromBytes("arcane_additions:vessel_regen".getBytes(StandardCharsets.UTF_8));
    /** The mana of each player at the end of their last tick (used on the server thread only). */
    private static final Map<UUID, Float> PREV = new HashMap<>();

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp) || sp.level().isClientSide) return;
        CompoundTag data = sp.getPersistentData();
        float acc = data.getFloat(ACC);
        List<ItemStack> vessels = vessels(sp);
        if (vessels.isEmpty() && acc <= 0F) {
            PREV.remove(sp.getUUID());
            return;
        }
        AttributeInstance maxI = sp.getAttribute(AttributeRegistry.MAX_MANA.get());
        if (maxI == null) return;
        MagicData md = MagicData.getPlayerMagicData(sp);
        float k = factor(maxI);
        float stored = sum(vessels);
        boolean changed = false;

        if (Math.abs(stored - acc) > 0.001F) {
            // a vessel came or went: your own mana stays what it was, the pool grows or shrinks by what the vessels hold
            float own = Math.max(0F, md.getMana() - acc * k);
            applyModifiers(sp, maxI, stored, k);
            md.setMana(own + stored * k);
            acc = stored;
            changed = true;
        } else {
            applyModifiers(sp, maxI, stored, k);
        }

        float m = md.getMana();
        float pool = acc * k;
        if (m < pool - 0.01F) {
            // the total fell below what the vessels hold: your own mana is gone and the vessels paid the rest
            spend(vessels, (pool - m) / k);
            stored = sum(vessels);
            acc = stored;
            applyModifiers(sp, maxI, stored, k);
            changed = true;
        } else {
            Float prev = PREV.get(sp.getUUID());
            float room = ManaVesselItem.MAX * vessels.size() - stored;
            if (prev != null && m > prev + 0.01F && room > 0.001F) {
                // some mana was recovered: a tenth of it goes into the vessels
                float add = Math.min(SHARE * (m - prev) / k, room);
                fill(vessels, add);
                stored = sum(vessels);
                acc = stored;
                applyModifiers(sp, maxI, stored, k);
                changed = true;
            }
        }
        data.putFloat(ACC, acc);
        PREV.put(sp.getUUID(), md.getMana());
        if (changed) Messages.sendToPlayer(new ClientboundSyncMana(md), sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        PREV.remove(e.getEntity().getUUID());
    }

    private static List<ItemStack> vessels(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof ManaVesselItem) out.add(s);
        }
        return out;
    }

    private static float sum(List<ItemStack> vessels) {
        float t = 0F;
        for (ItemStack s : vessels) t += ManaVesselItem.stored(s);
        return t;
    }

    private static void spend(List<ItemStack> vessels, float amount) {
        for (ItemStack s : vessels) {
            if (amount <= 0F) return;
            float have = ManaVesselItem.stored(s);
            float take = Math.min(have, amount);
            if (take > 0F) {
                ManaVesselItem.setStored(s, have - take);
                amount -= take;
            }
        }
    }

    private static void fill(List<ItemStack> vessels, float amount) {
        for (ItemStack s : vessels) {
            if (amount <= 0F) return;
            float have = ManaVesselItem.stored(s);
            float put = Math.min(ManaVesselItem.MAX - have, amount);
            if (put > 0F) {
                ManaVesselItem.setStored(s, have + put);
                amount -= put;
            }
        }
    }

    /** How much a point added to the maximum mana is worth after the multipliers of other modifiers. */
    private static float factor(AttributeInstance maxI) {
        double mb = 0D;
        for (AttributeModifier m : maxI.getModifiers(AttributeModifier.Operation.MULTIPLY_BASE)) mb += m.getAmount();
        double k = 1D + mb;
        for (AttributeModifier m : maxI.getModifiers(AttributeModifier.Operation.MULTIPLY_TOTAL)) k *= 1D + m.getAmount();
        return (float) Math.max(k, 0.01D);
    }

    /** Raises the maximum mana by what the vessels hold and lowers the regeneration by the same factor. */
    private static void applyModifiers(ServerPlayer p, AttributeInstance maxI, float stored, float k) {
        setModifier(maxI, MAX_ID, "aa_vessel_max", stored, AttributeModifier.Operation.ADDITION);
        AttributeInstance regenI = p.getAttribute(AttributeRegistry.MANA_REGEN.get());
        if (regenI == null) return;
        double amount = 0D;
        float pool = stored * k;
        if (pool > 0F) {
            double base = maxI.getValue() - pool;
            if (base > 0D) amount = base / (base + pool) - 1D;
        }
        setModifier(regenI, REGEN_ID, "aa_vessel_regen", amount, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    private static void setModifier(AttributeInstance inst, UUID id, String name, double amount, AttributeModifier.Operation op) {
        AttributeModifier existing = inst.getModifier(id);
        if (amount == 0D) {
            if (existing != null) inst.removeModifier(id);
            return;
        }
        if (existing != null) {
            if (Math.abs(existing.getAmount() - amount) < 1.0E-6D) return;
            inst.removeModifier(id);
        }
        inst.addTransientModifier(new AttributeModifier(id, name, amount, op));
    }
}
