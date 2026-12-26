package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Time Wager: you choose a time limit. For that long, every enemy you kill drops more: the shorter the time you chose,
 * the bigger the multiplier (x2 for 300 s, up to x10 for 10 s). The time keeps running through death.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class WagerHandler {
    public static final int MIN_SECONDS = 10, MAX_SECONDS = 300;
    private static final String LEFT = "aa_wager_left", MULT = "aa_wager_mult", PENDING = "aa_wager_pending";
    private static final int MAX_EXTRA_STACKS = 300;

    /** The drop multiplier for a time limit (2 to 10, whole numbers). */
    public static int multiplier(int seconds) {
        int s = Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
        return 2 + (int) Math.round((MAX_SECONDS - s) * 8.0 / (MAX_SECONDS - MIN_SECONDS));
    }

    public static boolean active(ServerPlayer p) {
        return p.getPersistentData().getInt(LEFT) > 0;
    }

    /** The spell was cast: the player may now choose a time (for one minute). */
    public static void allow(ServerPlayer p) {
        p.getPersistentData().putLong(PENDING, p.serverLevel().getGameTime() + 1200L);
        WagerNet.openScreen(p);
    }

    /** The player sent a time: it counts only right after a cast, and only once. */
    public static void choose(ServerPlayer p, int seconds) {
        CompoundTag root = p.getPersistentData();
        long until = root.getLong(PENDING);
        if (until <= 0 || p.serverLevel().getGameTime() > until || active(p)) return;
        root.remove(PENDING);
        int s = Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
        s = MIN_SECONDS + Math.round((s - MIN_SECONDS) / 5.0F) * 5;
        root.putInt(LEFT, s * 20);
        root.putInt(MULT, multiplier(s));
        p.sendSystemMessage(Component.translatable("ui.arcane_additions.wager.start", s, multiplier(s)).withStyle(ChatFormatting.GOLD));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        CompoundTag root = p.getPersistentData();
        int left = root.getInt(LEFT);
        if (left <= 0) return;
        left--;
        root.putInt(LEFT, left);
        if (left % 20 == 0 && left > 0) {
            p.displayClientMessage(Component.translatable("ui.arcane_additions.wager.left", root.getInt(MULT), left / 20).withStyle(ChatFormatting.GOLD), true);
        }
        if (left == 0) {
            root.remove(MULT);
            p.sendSystemMessage(Component.translatable("ui.arcane_additions.wager.end").withStyle(ChatFormatting.GRAY));
        }
    }

    /** The time keeps running through death. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        CompoundTag old = e.getOriginal().getPersistentData();
        CompoundTag now = e.getEntity().getPersistentData();
        if (old.getInt(LEFT) > 0) {
            now.putInt(LEFT, old.getInt(LEFT));
            now.putInt(MULT, old.getInt(MULT));
        }
    }

    private static ServerPlayer killer(net.minecraft.world.damagesource.DamageSource src, LivingEntity dead) {
        if (!(dead instanceof Enemy) || !(src.getEntity() instanceof ServerPlayer p)) return null;
        return active(p) ? p : null;
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        ServerPlayer p = killer(e.getSource(), e.getEntity());
        if (p == null || !(e.getEntity().level() instanceof ServerLevel level)) return;
        int m = p.getPersistentData().getInt(MULT);
        if (m <= 1) return;
        List<ItemEntity> extra = new ArrayList<>();
        for (ItemEntity ie : e.getDrops()) {
            ItemStack s = ie.getItem();
            if (s.isEmpty()) continue;
            int max = Math.max(1, s.getMaxStackSize());
            long total = (long) s.getCount() * m;
            int first = (int) Math.min(total, max);
            ItemStack f = s.copy();
            f.setCount(first);
            ie.setItem(f);
            long rest = total - first;
            while (rest > 0 && extra.size() < MAX_EXTRA_STACKS) {
                int n = (int) Math.min(rest, max);
                ItemStack c = s.copy();
                c.setCount(n);
                extra.add(new ItemEntity(level, ie.getX(), ie.getY(), ie.getZ(), c));
                rest -= n;
            }
        }
        e.getDrops().addAll(extra);
    }

    @SubscribeEvent
    public static void onXp(LivingExperienceDropEvent e) {
        ServerPlayer p = e.getAttackingPlayer() instanceof ServerPlayer sp ? sp : null;
        if (p == null || !(e.getEntity() instanceof Enemy) || !active(p)) return;
        int m = p.getPersistentData().getInt(MULT);
        if (m > 1) e.setDroppedExperience(e.getDroppedExperience() * m);
    }
}
