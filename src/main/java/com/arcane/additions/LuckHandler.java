package com.arcane.additions;

import com.arcane.additions.mobs.BossMob;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LootingLevelEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * What the luck of a trait does. Vanilla luck only changes fishing and a few chests, so on its own a luck trait could not
 * be felt. Points are +3 per 100%: good luck raises the looting level (one level per 2 points) and gives ores a second
 * set of drops (10% per point); bad luck loses each drop of a killed mob with 10% per point.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class LuckHandler {
    private static final double CHANCE_PER_POINT = 0.10;

    @SubscribeEvent
    public static void onLooting(LootingLevelEvent e) {
        if (e.getDamageSource() == null || !(e.getDamageSource().getEntity() instanceof ServerPlayer p)) return;
        int bonus = (int) (TraitHandler.luckPoints(p) / 2.0);
        if (bonus > 0) e.setLootingLevel(e.getLootingLevel() + bonus);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        // what a player carried and what the big bosses leave is never lost
        if (e.getEntity() instanceof Player || e.getEntity() instanceof BossMob) return;
        double points = TraitHandler.luckPoints(p);
        if (points >= 0) return;
        e.getDrops().removeIf((ItemEntity item) -> p.getRandom().nextDouble() < -points * CHANCE_PER_POINT);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockState state = e.getState();
        if (!state.is(Tags.Blocks.ORES) || !p.hasCorrectToolForDrops(state)) return;
        double points = TraitHandler.luckPoints(p);
        if (points <= 0 || p.getRandom().nextDouble() >= points * CHANCE_PER_POINT) return;
        ItemStack tool = p.getMainHandItem();
        if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0) return;
        BlockPos pos = e.getPos();
        for (ItemStack drop : Block.getDrops(state, level, pos, level.getBlockEntity(pos), p, tool)) {
            // an ore that drops itself could be placed and broken again and again
            if (!drop.is(state.getBlock().asItem())) Block.popResource(level, pos, drop);
        }
    }
}
