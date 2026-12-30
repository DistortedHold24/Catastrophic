package com.catastrophic.server;

import com.catastrophic.Config;
import com.catastrophic.health.HealthState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Hands that are gone hold nothing. The one that is left does the work of both, as well as it can. */
final class Hands {
    private Hands() {}

    static void tick(ServerPlayer player, HealthState state) {
        boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT;
        if (state.lostHand != 0 && !state.handless(state.lostHand == 2)) { // It is back, or this is another body.
            player.setMainArm(state.lostHand == 2 ? HumanoidArm.RIGHT : HumanoidArm.LEFT);
            state.lostHand = 0;
            return;
        }
        if (!Config.EMPTY_HANDS.get() || player.isSpectator()) return;
        boolean main = state.handless(rightHanded), other = state.handless(!rightHanded);
        if (main && !other) {
            if (state.lostHand == 0) state.lostHand = (byte) (rightHanded ? 2 : 1);
            player.setMainArm(player.getMainArm().getOpposite());
            other = true;
            main = false;
        }
        if (other) slip(player, InteractionHand.OFF_HAND);
        if (main) slip(player, InteractionHand.MAIN_HAND);
    }

    /** Into the backpack if there is room, else to the ground. */
    private static void slip(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) return;
        player.setItemInHand(hand, ItemStack.EMPTY);
        Inventory inventory = player.getInventory();
        for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++) {
            if (!inventory.getItem(slot).isEmpty()) continue;
            inventory.setItem(slot, stack);
            return;
        }
        player.drop(stack, false);
    }
}
