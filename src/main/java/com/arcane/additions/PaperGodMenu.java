package com.arcane.additions;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * The screen of the Paper God's Hair: a vanilla six-row chest whose items are only buttons, so nothing is needed on the
 * client. Top: the traits the player has (pick the two to remove), in pages when there are more than fit. Middle: three
 * offered traits (pick one). Bottom: cancel, the page buttons and confirm. Nothing happens and the item is kept until confirm is pressed.
 */
public class PaperGodMenu extends ChestMenu {
    private static final int SHOWN_TRAITS = 36;
    private static final int[] OFFER_SLOTS = {38, 40, 42};
    private static final int CANCEL_SLOT = 45;
    private static final int CONFIRM_SLOT = 49;
    private static final int PREVIOUS_SLOT = 48;
    private static final int NEXT_SLOT = 50;

    private final ServerPlayer player;
    private final InteractionHand hand;
    private final SimpleContainer buttons;
    private final List<String> own;
    private final List<String> offers;
    private final TreeSet<Integer> remove = new TreeSet<>();
    private int pick = -1;
    private int page;

    public PaperGodMenu(int id, Inventory inventory, ServerPlayer player, InteractionHand hand) {
        this(id, inventory, player, hand, new SimpleContainer(54));
    }

    private PaperGodMenu(int id, Inventory inventory, ServerPlayer player, InteractionHand hand, SimpleContainer buttons) {
        super(MenuType.GENERIC_9x6, id, inventory, buttons, 6);
        this.player = player;
        this.hand = hand;
        this.buttons = buttons;
        this.own = TraitHandler.traitTexts(player);
        this.offers = TraitHandler.paperOffers(player);
        draw();
    }

    private void draw() {
        buttons.clearContent();
        int first = page * SHOWN_TRAITS;
        for (int i = first; i < own.size() && i < first + SHOWN_TRAITS; i++) {
            boolean on = remove.contains(i);
            buttons.setItem(i - first, button(on ? Items.RED_DYE : Items.PAPER,
                    on ? "消す(体質 " + (i + 1) + ")" : "今の体質 " + (i + 1),
                    on ? ChatFormatting.RED : ChatFormatting.WHITE, own.get(i), on));
        }
        String where = "(" + (page + 1) + "/" + pages() + "ページ、全部で" + own.size() + "個)";
        if (page > 0) {
            buttons.setItem(PREVIOUS_SLOT, button(Items.ARROW, "前のページ " + where, ChatFormatting.YELLOW, "", false));
        }
        if (page < pages() - 1) {
            buttons.setItem(NEXT_SLOT, button(Items.ARROW, "次のページ " + where, ChatFormatting.YELLOW, "", false));
        }
        for (int i = 0; i < offers.size() && i < OFFER_SLOTS.length; i++) {
            boolean on = pick == i;
            buttons.setItem(OFFER_SLOTS[i], button(on ? Items.ENCHANTED_BOOK : Items.BOOK,
                    on ? "これを付ける" : "選べる体質 " + (i + 1), on ? ChatFormatting.GREEN : ChatFormatting.AQUA, offers.get(i), on));
        }
        buttons.setItem(CANCEL_SLOT, button(Items.BARRIER, "やめる(アイテムは減りません)", ChatFormatting.RED, "", false));
        boolean ready = remove.size() == 2 && pick >= 0;
        buttons.setItem(CONFIRM_SLOT, button(ready ? Items.LIME_DYE : Items.GRAY_DYE,
                ready ? "決定" : "消す体質を2つ(" + remove.size() + "/2)、付ける体質を1つ(" + (pick >= 0 ? 1 : 0) + "/1)",
                ready ? ChatFormatting.GREEN : ChatFormatting.GRAY, "", ready));
    }

    private int pages() {
        return Math.max(1, (own.size() + SHOWN_TRAITS - 1) / SHOWN_TRAITS);
    }

    private static ItemStack button(net.minecraft.world.item.Item item, String name, ChatFormatting color, String text, boolean glint) {
        ItemStack stack = new ItemStack(item);
        stack.setHoverName(Component.literal(name).withStyle(s -> s.withColor(color).withItalic(false)));
        if (!text.isEmpty()) {
            ListTag lore = new ListTag();
            for (String line : text.split(" / ")) {
                ChatFormatting c = line.startsWith("バフ") ? ChatFormatting.GREEN : ChatFormatting.RED;
                lore.add(StringTag.valueOf(Component.Serializer.toJson(
                        Component.literal(line).withStyle(s -> s.withColor(c).withItalic(false)))));
            }
            CompoundTag display = stack.getOrCreateTagElement("display");
            display.put("Lore", lore);
        }
        if (glint) {
            stack.enchant(Enchantments.UNBREAKING, 1);
            stack.getOrCreateTag().putInt("HideFlags", 1);
        }
        return stack;
    }

    /** Every click is handled here: the items are never picked up or moved. */
    @Override
    public void clicked(int slot, int mouse, ClickType type, Player who) {
        if (who == player && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) && slot >= 0 && slot < 54) {
            press(slot);
        }
        sendAllDataToRemote(); // puts back whatever the client thought it had moved
    }

    private void press(int slot) {
        if (slot < SHOWN_TRAITS) {
            int trait = page * SHOWN_TRAITS + slot;
            if (trait < own.size() && !remove.remove(trait) && remove.size() < 2) remove.add(trait);
        } else if (slot == PREVIOUS_SLOT) {
            if (page > 0) page--;
        } else if (slot == NEXT_SLOT) {
            if (page < pages() - 1) page++;
        } else if (slot == CANCEL_SLOT) {
            player.closeContainer();
            return;
        } else if (slot == CONFIRM_SLOT) {
            confirm();
            return;
        } else {
            for (int i = 0; i < offers.size() && i < OFFER_SLOTS.length; i++) {
                if (slot == OFFER_SLOTS[i]) pick = i;
            }
        }
        draw();
    }

    private void confirm() {
        if (remove.size() != 2 || pick < 0) return;
        ItemStack held = player.getItemInHand(hand);
        // the traits may have changed while the screen was open: then nothing is done
        if (!held.is(AddonItems.PAPER_GOD_HAIR.get()) || !own.equals(TraitHandler.traitTexts(player))
                || !offers.equals(TraitHandler.paperOffers(player))) {
            player.closeContainer();
            return;
        }
        TraitHandler.paperExchange(player, new ArrayList<>(remove), pick);
        if (!player.getAbilities().instabuild) held.shrink(1);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE,
                SoundSource.PLAYERS, 0.7F, 1.3F);
        player.closeContainer();
    }

    @Override
    public ItemStack quickMoveStack(Player who, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player who) {
        return who.getItemInHand(hand).is(AddonItems.PAPER_GOD_HAIR.get());
    }
}
