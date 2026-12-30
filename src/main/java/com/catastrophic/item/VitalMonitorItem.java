package com.catastrophic.item;

import com.catastrophic.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Worn on the wrist. Only its wearer can open the health panel. */
public final class VitalMonitorItem extends ToolItem {
    public VitalMonitorItem() {
        super(new Properties().stacksTo(1));
    }

    /** Strapped on by using it, like armour. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (MonitorSlot.equipped(player)) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            MonitorSlot.wrist(player).setItem(0, stack.copyWithCount(1));
            level.playSound(null, player.blockPosition(), ModSounds.MONITOR_ON.get(), SoundSource.PLAYERS, 0.6F, 1);
        }
        return InteractionResultHolder.sidedSuccess(ItemStack.EMPTY, level.isClientSide);
    }
}
