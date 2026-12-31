package com.catastrophic.item;

import net.minecraft.world.item.ItemStack;

/** Stays on the table when something has been ground in it, a little more worn each time. */
final class MortarItem extends ToolItem {
    MortarItem() {
        super(new Properties().durability(64));
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return stack.getDamageValue() + 1 < stack.getMaxDamage();
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        if (!hasCraftingRemainingItem(stack)) return ItemStack.EMPTY;
        ItemStack worn = stack.copyWithCount(1);
        worn.setDamageValue(stack.getDamageValue() + 1);
        return worn;
    }
}
