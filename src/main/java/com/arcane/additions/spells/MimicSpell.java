package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.item.Scroll;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

/**
 * Mimic: casts a random spell that a random OTHER player on the server has equipped.
 * Only worn gear counts: items in Curios slots (spellbook, rings, necklaces...), the weapon in either hand and armor.
 * Spells that merely sit in someone's inventory (scrolls and so on) and your own spells are never picked.
 * The copied spell is cast at the level whose rarity is the same as the rarity of this Mimic's own level;
 * if the copied spell has no level of that rarity, it is cast at its maximum level.
 */
@AutoSpellConfig
public class MimicSpell extends AddonSpell {

    public MimicSpell() {
        super("mimic", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 5, 30,
                CastType.INSTANT, 0, 30, 5, 1, 0);
    }

    /** Adds every spell in the container of the stack (scrolls and the Mimic itself are skipped). */
    private static void collect(ItemStack stack, List<AbstractSpell> out) {
        if (stack.isEmpty() || stack.getItem() instanceof Scroll || !ISpellContainer.isSpellContainer(stack)) return;
        for (SpellData data : ISpellContainer.get(stack).getActiveSpells()) {
            AbstractSpell spell = data.getSpell();
            if (spell == null || spell == SpellRegistry.none() || spell instanceof MimicSpell) continue;
            out.add(spell);
        }
    }

    /** Every spell on the equipment of the player: Curios slots, both hands and the armor. */
    private static List<AbstractSpell> equippedSpells(ServerPlayer owner) {
        List<AbstractSpell> out = new ArrayList<>();
        collect(owner.getMainHandItem(), out);
        collect(owner.getOffhandItem(), out);
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            collect(owner.getItemBySlot(slot), out);
        }
        Predicate<ItemStack> any = s -> !s.isEmpty();
        List<SlotResult> curios = CuriosApi.getCuriosHelper().findCurios(owner, any);
        for (SlotResult result : curios) {
            collect(result.stack(), out);
        }
        return out;
    }

    /** The level of the spell that has the given rarity (the highest such level), or its maximum level if none has. */
    private static int levelForRarity(AbstractSpell spell, SpellRarity rarity) {
        int max = Math.max(spell.getMinLevel(), spell.getMaxLevel());
        for (int lvl = max; lvl >= spell.getMinLevel(); lvl--) {
            if (spell.getRarity(lvl) == rarity) return lvl;
        }
        return max;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (level instanceof ServerLevel sl && caster instanceof ServerPlayer sp && sl.getServer() != null) {
            SpellRarity rarity = getRarity(spellLevel);
            List<ServerPlayer> players = new ArrayList<>(sl.getServer().getPlayerList().getPlayers());
            players.remove(sp);
            Collections.shuffle(players, new Random(level.random.nextLong()));
            boolean done = false;
            for (ServerPlayer owner : players) {
                List<AbstractSpell> pool = equippedSpells(owner);
                if (pool.isEmpty()) continue;
                AbstractSpell spell = pool.get(level.random.nextInt(pool.size()));
                int castLevel = levelForRarity(spell, rarity);
                sl.sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1.0, sp.getZ(), 25, 0.4, 0.6, 0.4, 0.1);
                try {
                    spell.onCast(level, castLevel, caster, CastSource.NONE, MagicData.getPlayerMagicData(sp));
                } catch (Exception ignored) {
                    // A spell that cannot be cast this way is simply lost.
                }
                sp.displayClientMessage(Component.translatable("ui.arcane_additions.mimic_result",
                        spell.getDisplayName(sp), castLevel, owner.getDisplayName()), true);
                done = true;
                break;
            }
            if (!done) {
                sp.displayClientMessage(Component.translatable("ui.arcane_additions.mimic_none"), true);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
