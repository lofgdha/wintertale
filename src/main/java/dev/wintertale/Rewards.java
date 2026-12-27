package dev.wintertale;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What the calendar and Ded Moroz give. */
final class Rewards {
    private static final List<Supplier<ItemStack>> WINDOWS = List.of(
            () -> new ItemStack(WinterTale.MANDARIN.get(), 4),
            () -> new ItemStack(WinterTale.GARLAND_WARM.get(), 7),
            () -> new ItemStack(WinterTale.GINGERBREAD.get(), 6),
            () -> new ItemStack(Items.GOLD_INGOT, 5),
            () -> new ItemStack(WinterTale.MISTLETOE.get()),
            () -> new ItemStack(WinterTale.COCOA.get(), 2),
            () -> new ItemStack(Items.EXPERIENCE_BOTTLE, 12),
            () -> new ItemStack(WinterTale.SNOW_GLOBE.get()),
            () -> new ItemStack(Items.FIREWORK_ROCKET, 16),
            () -> new ItemStack(WinterTale.OLIVIER.get(), 2),
            () -> new ItemStack(Items.DIAMOND, 3),
            () -> new ItemStack(Items.GOLDEN_APPLE, 2));

    private static final List<Supplier<ItemStack>> NIGHT = List.of(
            () -> new ItemStack(Items.DIAMOND, 1),
            () -> new ItemStack(Items.EMERALD, 4),
            () -> new ItemStack(Items.GOLDEN_CARROT, 8),
            () -> new ItemStack(Items.EXPERIENCE_BOTTLE, 8),
            () -> new ItemStack(Items.IRON_INGOT, 12),
            () -> new ItemStack(WinterTale.MANDARIN.get(), 8),
            () -> new ItemStack(WinterTale.GINGERBREAD.get(), 8),
            () -> new ItemStack(Items.FIREWORK_ROCKET, 12),
            () -> new ItemStack(Items.NAME_TAG));

    private Rewards() {}

    static ItemStack window(int index) {
        return WINDOWS.get(index).get();
    }

    static ItemStack night(RandomSource random) {
        return NIGHT.get(random.nextInt(NIGHT.size())).get();
    }

    /** Tops the player's snowballs up to the given number. */
    static void refillSnowballs(Player player, int upTo) {
        int have = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.SNOWBALL)) {
                have += stack.getCount();
            }
        }
        if (have < upTo) {
            giveSnowballs(player, upTo - have);
        }
    }

    /** Snowballs go to the hand if it is free: in the middle of a fight nobody wants to look for them. */
    static void giveSnowballs(Player player, int count) {
        reload(player);
        ItemStack stack = new ItemStack(Items.SNOWBALL, count);
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else {
            give(player, stack);
        }
    }

    /** Moves a spare stack of snowballs into an empty hand. */
    static void reload(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return;
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.SNOWBALL)) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                return;
            }
        }
    }

    static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
