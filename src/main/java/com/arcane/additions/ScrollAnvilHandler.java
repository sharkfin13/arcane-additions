package com.arcane.additions;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Anvil upgrades for the Random Scrolls:
 * Random Scroll + Iron Block = Lv.1, Lv.1 + Gold Block = Lv.2, Lv.2 + Diamond Block = Lv.3,
 * Lv.3 + Ancient Relic Block = Lv.4, Lv.4 + Netherite Block = Lv.5.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class ScrollAnvilHandler {

    /** Returns the material needed to upgrade into the given target level (1 to 5). */
    private static Item material(int targetLevel) {
        return switch (targetLevel) {
            case 1 -> Items.IRON_BLOCK;
            case 2 -> Items.GOLD_BLOCK;
            case 3 -> Items.DIAMOND_BLOCK;
            case 4 -> AddonBlocks.ANCIENT_RELIC_BLOCK.get().asItem();
            case 5 -> Items.NETHERITE_BLOCK;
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

    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (left.isEmpty() || right.isEmpty() || left.getCount() != 1) return;
        int current = currentLevel(left);
        if (current < 0 || current >= 5) return;
        int target = current + 1;
        if (right.getItem() != material(target)) return;

        ItemStack out = new ItemStack(AddonItems.LEVEL_SCROLLS.get(target - 1).get());
        event.setOutput(out);
        event.setMaterialCost(1);
        event.setCost(5 * target);
    }
}
