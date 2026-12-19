package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * The rules of the Replicate spell and the price it leaves behind.
 * Price (60 s, kept through death): your health is capped at one heart, your sight is dim, and your mana does not regenerate.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class DuplicateHandler {
    private static final String LEFT = "aa_replicate_left";
    public static final int TICKS = 60 * 20;
    private static final UUID HP_ID = UUID.nameUUIDFromBytes("arcane_additions:replicate_hp".getBytes(StandardCharsets.UTF_8));
    private static final UUID REGEN_ID = UUID.nameUUIDFromBytes("arcane_additions:replicate_regen".getBytes(StandardCharsets.UTF_8));

    /** Why the item cannot be copied (the end of a lang key), or null if it can. */
    public static String refusal(ItemStack s) {
        if (s.isEmpty()) return "empty";
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        String path = id == null ? "" : id.getPath();
        CompoundTag tag = s.getTag();
        if (path.contains("scroll") || path.contains("spell_book") || path.contains("spellbook")
                || path.endsWith("_ink") || path.contains("_ink_") || path.equals("ink")
                || (tag != null && tag.contains("ISB_Spells"))) return "magic";
        if (s.getMaxStackSize() <= 1) return "single";
        if (s.isEnchanted() || (tag != null && tag.contains("StoredEnchantments"))) return "enchanted";
        if (tag != null && (tag.contains("Potion") || tag.contains("CustomPotionEffects"))) return "potion";
        return null;
    }

    /** One copy, without anything that was inside the original. */
    public static ItemStack copyOf(ItemStack s) {
        boolean holder = s.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent();
        if (holder) return new ItemStack(s.getItem(), 1);
        ItemStack c = s.copy();
        c.setCount(1);
        CompoundTag tag = c.getTag();
        if (tag != null) {
            tag.remove("Items");
            if (tag.contains("BlockEntityTag", 10)) {
                CompoundTag be = tag.getCompound("BlockEntityTag");
                be.remove("Items");
                be.remove("LootTable");
                be.remove("LootTableSeed");
                if (be.isEmpty()) tag.remove("BlockEntityTag");
            }
            if (tag.isEmpty()) c.setTag(null);
        }
        return c;
    }

    public static void start(ServerPlayer p) {
        p.getPersistentData().putInt(LEFT, TICKS);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        CompoundTag root = p.getPersistentData();
        int left = root.getInt(LEFT);
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance regen = p.getAttribute(AttributeRegistry.MANA_REGEN.get());
        if (left <= 0) {
            if (hp != null && hp.getModifier(HP_ID) != null) hp.removeModifier(HP_ID);
            if (regen != null && regen.getModifier(REGEN_ID) != null) regen.removeModifier(REGEN_ID);
            return;
        }
        left--;
        root.putInt(LEFT, left);
        if (regen != null && regen.getModifier(REGEN_ID) == null) {
            regen.addTransientModifier(new AttributeModifier(REGEN_ID, "replicate_regen", -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        if (hp != null && (left % 20 == 0 || hp.getModifier(HP_ID) == null)) {
            hp.removeModifier(HP_ID);
            double v = hp.getValue();
            if (v > 2.0) {
                hp.addTransientModifier(new AttributeModifier(HP_ID, "replicate_hp", 2.0 / v - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        if (left % 20 == 0 || !p.hasEffect(MobEffects.DARKNESS)) {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false, false));
        }
        if (left == 0) {
            if (hp != null) hp.removeModifier(HP_ID);
            if (regen != null) regen.removeModifier(REGEN_ID);
        }
    }

    /** The price survives death. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        int left = e.getOriginal().getPersistentData().getInt(LEFT);
        if (left > 0) e.getEntity().getPersistentData().putInt(LEFT, left);
    }
}
