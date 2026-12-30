package top.theillusivec4.curios.api;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.util.LazyOptional;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

public final class CuriosApi {
    private CuriosApi() {}

    public static LazyOptional<ICuriosItemHandler> getCuriosInventory(LivingEntity wearer) {
        throw new AssertionError();
    }
}
