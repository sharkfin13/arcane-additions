package com.arcane.additions;

import io.redspace.ironsspellbooks.gui.arcane_anvil.ArcaneAnvilMenu;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Upgrades for the Random Scrolls, done in the Iron's Spells Arcane Anvil and paid with its inks:
 * Random Scroll + Common Ink = Lv.1, Lv.1 + Uncommon Ink = Lv.2, Lv.2 + Rare Ink = Lv.3,
 * Lv.3 + Epic Ink = Lv.4, Lv.4 + Legendary Ink = Lv.5.
 * The Arcane Anvil has no hook for outside recipes, so while a player has it open we fill its result slot ourselves.
 * Taking the result uses the anvil's own logic (it uses up one of each input).
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class ScrollAnvilHandler {

    /** Returns the ink needed to upgrade into the given target level (1 to 5). */
    private static Item material(int targetLevel) {
        return switch (targetLevel) {
            case 1 -> ItemRegistry.INK_COMMON.get();
            case 2 -> ItemRegistry.INK_UNCOMMON.get();
            case 3 -> ItemRegistry.INK_RARE.get();
            case 4 -> ItemRegistry.INK_EPIC.get();
            case 5 -> ItemRegistry.INK_LEGENDARY.get();
            default -> Items.AIR;
        };
    }

    /** Current level of the scroll: 0 for the fully random scroll, 1-5 for level scrolls, -1 for anything else. */
    private static int currentLevel(ItemStack stack) {
        if (stack.getItem() == AddonItems.RANDOM_SCROLL.get()) return 0;
        for (int i = 0; i < AddonItems.LEVEL_SCROLLS.size(); i++) {
            if (stack.getItem() == AddonItems.LEVEL_SCROLLS.get(i).get()) return i + 1;
        }
        return -1;
    }

    /** The upgraded scroll for these two inputs, or an empty stack when they do not fit. */
    private static ItemStack upgrade(ItemStack left, ItemStack right) {
        if (left.isEmpty() || right.isEmpty() || left.getCount() != 1) return ItemStack.EMPTY;
        int current = currentLevel(left);
        if (current < 0 || current >= 5) return ItemStack.EMPTY;
        int target = current + 1;
        if (right.getItem() != material(target)) return ItemStack.EMPTY;
        return new ItemStack(AddonItems.LEVEL_SCROLLS.get(target - 1).get());
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        if (!(event.player.containerMenu instanceof ArcaneAnvilMenu menu)) return;
        Slot result = menu.getSlot(2);
        if (!result.getItem().isEmpty()) return;
        ItemStack out = upgrade(menu.getSlot(0).getItem(), menu.getSlot(1).getItem());
        if (!out.isEmpty()) {
            result.set(out);
        }
    }
}
