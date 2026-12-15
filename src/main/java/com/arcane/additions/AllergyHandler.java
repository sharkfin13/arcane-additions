package com.arcane.additions;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The allergy traits (see TraitHandler).
 * Iron allergy: items made of or with iron cannot be held. They cannot be picked up, and whatever iron item ends up
 * in the inventory, the armor slots or the off hand (or on the cursor) is thrown out again.
 * Meat, fish and vegetable allergy: eating such food gives Poison and Hunger.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class AllergyHandler {
    private static final Map<Item, Boolean> IRON = new ConcurrentHashMap<>();
    private static final Map<Item, Integer> FOOD = new ConcurrentHashMap<>();

    private static final TagKey<Item>[] IRON_TAGS = tags("ingots/iron", "nuggets/iron", "raw_materials/iron",
            "storage_blocks/iron", "storage_blocks/raw_iron", "ores/iron", "plates/iron", "rods/iron", "gears/iron");

    private static TagKey<Item>[] tags(String... names) {
        @SuppressWarnings("unchecked")
        TagKey<Item>[] out = new TagKey[names.length];
        for (int i = 0; i < names.length; i++) {
            out[i] = TagKey.create(Registries.ITEM, new ResourceLocation("forge", names[i]));
        }
        return out;
    }

    /** Things that are built from iron without having "iron" in their name. */
    private static final Set<String> IRON_ITEMS = Set.of(
            "bucket", "water_bucket", "lava_bucket", "milk_bucket", "powder_snow_bucket", "axolotl_bucket",
            "cod_bucket", "salmon_bucket", "pufferfish_bucket", "tropical_fish_bucket", "tadpole_bucket",
            "shears", "compass", "recovery_compass", "hopper", "minecart", "chest_minecart", "furnace_minecart",
            "hopper_minecart", "tnt_minecart", "command_block_minecart", "rail", "powered_rail", "detector_rail",
            "activator_rail", "anvil", "chipped_anvil", "damaged_anvil", "cauldron", "flint_and_steel",
            "tripwire_hook", "lantern", "soul_lantern", "chain", "chainmail_helmet", "chainmail_chestplate",
            "chainmail_leggings", "chainmail_boots", "blast_furnace", "smithing_table", "stonecutter", "piston",
            "sticky_piston", "crossbow", "shield", "lodestone", "trapped_chest", "heavy_weighted_pressure_plate");

    private static boolean isIron(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return IRON.computeIfAbsent(stack.getItem(), item -> {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
            if (key != null) {
                String path = key.getPath();
                if (IRON_ITEMS.contains(path) || Arrays.asList(path.split("_")).contains("iron")) return true;
            }
            ItemStack sample = new ItemStack(item);
            for (TagKey<Item> tag : IRON_TAGS) {
                if (sample.is(tag)) return true;
            }
            return false;
        });
    }

    // ---- iron allergy ----------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide || p.isCreative() || p.isSpectator()) return;
        if (!isIron(e.getItem().getItem())) return;
        if (TraitHandler.hasAllergy(p, TraitHandler.ALLERGY_IRON)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 10 != 3 || p.isCreative() || p.isSpectator()) return;
        if (!TraitHandler.hasAllergy(p, TraitHandler.ALLERGY_IRON)) return;
        boolean thrown = false;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (isIron(s)) {
                inv.setItem(i, ItemStack.EMPTY);
                throwAway(p, s);
                thrown = true;
            }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (isIron(carried)) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
            throwAway(p, carried);
            thrown = true;
        }
        if (thrown) {
            p.displayClientMessage(Component.literal("鉄アレルギーで鉄の物を持てない！").withStyle(ChatFormatting.RED), true);
        }
    }

    private static void throwAway(ServerPlayer p, ItemStack stack) {
        ItemEntity item = p.drop(stack, true);
        if (item != null) item.setPickUpDelay(60);
    }

    // ---- food allergies ----------------------------------------------------------------------------------------------

    private static int foodKind(Item item) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        if (key == null) return 0;
        String[] tokens = key.getPath().split("_");
        for (String t : tokens) {
            switch (t) {
                case "meat", "beef", "pork", "porkchop", "chicken", "mutton", "rabbit", "flesh", "steak" -> {
                    return TraitHandler.ALLERGY_MEAT;
                }
                case "fish", "cod", "salmon", "pufferfish" -> {
                    return TraitHandler.ALLERGY_FISH;
                }
                case "carrot", "potato", "beetroot", "vegetable", "kelp", "mushroom" -> {
                    return TraitHandler.ALLERGY_VEGETABLE;
                }
                default -> {
                }
            }
        }
        return 0;
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItem();
        if (stack.isEmpty() || stack.getFoodProperties(p) == null) return;
        int kind = FOOD.computeIfAbsent(stack.getItem(), AllergyHandler::foodKind);
        if (kind == 0 || !TraitHandler.hasAllergy(p, kind)) return;
        p.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 600, 1));
        p.displayClientMessage(Component.literal("アレルギーで体調が悪くなった！").withStyle(ChatFormatting.RED), true);
    }
}
