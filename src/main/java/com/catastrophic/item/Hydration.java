package com.catastrophic.item;

import net.minecraft.world.item.BowlFoodItem;
import net.minecraft.world.item.HoneyBottleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.SuspiciousStewItem;
import net.minecraft.world.item.UseAnim;

/** How much water is in whatever can be eaten or drunk, in percent of what the body holds. */
public final class Hydration {
    private Hydration() {}

    /** Dry food takes some. */
    public static float of(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof MedicalItem medicine) {
            return switch (medicine.treatment) {
                case REHYDRATION_SALTS -> 45;
                case CHAMOMILE_TEA, MEADOWSWEET_TEA -> 25;
                case AYAHUASCA -> 8;
                default -> 0;
            };
        }
        if (item instanceof HoneyBottleItem) return 8;
        if (item instanceof MilkBucketItem) return 40;
        if (stack.getUseAnimation() == UseAnim.DRINK) return 32;
        if (!stack.isEdible()) return 0;
        if (item instanceof BowlFoodItem || item instanceof SuspiciousStewItem) return 18;
        if (item == Items.MELON_SLICE) return 9;
        if (item == Items.APPLE || item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.CHORUS_FRUIT) return 5;
        if (item == Items.SWEET_BERRIES || item == Items.GLOW_BERRIES || item == Items.CARROT || item == Items.BEETROOT || item == Items.GOLDEN_CARROT) return 3;
        return item == Items.BREAD || item == Items.COOKIE || item == Items.DRIED_KELP || item == Items.ROTTEN_FLESH ? -3 : 0;
    }
}
