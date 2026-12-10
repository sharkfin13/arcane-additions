package com.arcane.additions;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the spells stored on an item straight from its NBT.
 * Iron's Spells changed the element type of ISpellContainer.getActiveSpells() between versions
 * (SpellData became SpellSlot), so calling it from a jar built for another version throws a ClassCastException.
 * The NBT layout ("irons_spellbooks:spell_container" -> data[] -> id) is the same in every version.
 */
public final class SpellNbt {
    private static final String CONTAINER = "irons_spellbooks:spell_container";

    private SpellNbt() {}

    /** The spells (no duplicates removed, "none" skipped) written on the stack; never throws. */
    public static List<AbstractSpell> spellsOf(ItemStack stack) {
        List<AbstractSpell> out = new ArrayList<>();
        try {
            if (stack == null || stack.isEmpty() || !stack.hasTag()) return out;
            CompoundTag tag = stack.getTag();
            if (tag == null || !tag.contains(CONTAINER, Tag.TAG_COMPOUND)) return out;
            ListTag data = tag.getCompound(CONTAINER).getList("data", Tag.TAG_COMPOUND);
            for (int i = 0; i < data.size(); i++) {
                String id = data.getCompound(i).getString("id");
                if (id.isEmpty()) continue;
                AbstractSpell spell = SpellRegistry.getSpell(id);
                if (spell != null && spell != SpellRegistry.none()) out.add(spell);
            }
        } catch (RuntimeException ignored) {
            // A tooltip or a copy must never break because of a stack in an unexpected shape.
        }
        return out;
    }
}
