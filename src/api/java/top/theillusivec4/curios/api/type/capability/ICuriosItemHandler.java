package top.theillusivec4.curios.api.type.capability;

import net.minecraft.world.item.Item;

public interface ICuriosItemHandler {
    default boolean isEquipped(Item item) {
        throw new AssertionError();
    }
}
