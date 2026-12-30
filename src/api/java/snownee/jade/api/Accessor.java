package snownee.jade.api;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;

public interface Accessor<T extends HitResult> {
    ItemStack getPickedResult();

    Object getTarget();
}
